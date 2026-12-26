package org.bytechen.rottenruins.client.combat.slash.trail.anchors;

import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import org.bytechen.rottenruins.client.rend.glint.LateOutlineRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bytechen.rottenruins.api.combat.slash.*;
import org.bytechen.rottenruins.client.combat.slash.SlashClient;
import org.bytechen.rottenruins.client.combat.slash.trail.*;
import org.bytechen.rottenruins.client.rend.glint.HeldItemOutlineRenderer;
import org.bytechen.rottenruins.client.rend.glint.ShaderPackDetector;
import org.bytechen.rottenruins.client.rend.slash.ItemSlashAnimation;
import org.bytechen.rottenruins.core.combat.slash.TrailHistory;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.*;

/** Samples the SAME final model matrix used to render the blade; never projects a HUD quad. */
@Mod.EventBusSubscriber(modid="rotten_ruins",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class TrackedSlashTrails {
    private record Scope(AbstractClientPlayer player, ItemStack stack, ItemDisplayContext context, boolean first) {}
    private static final Deque<Scope> SCOPES = new ArrayDeque<>();
    private static final Map<AbstractClientPlayer, State[]> STATES = new WeakHashMap<>();
    private record BoneState(BoneTrail trail, SlashTrail material, SlashEffect effect) {}
    private static final Map<LivingEntity, BoneState> BONES = new WeakHashMap<>();
    private record SolvedFrame(ItemDisplayContext context,int sequence,double time,Matrix4f modelPose) {}
    private static final Map<AbstractClientPlayer,SolvedFrame[]> FRAMES=new WeakHashMap<>();
    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new BufferBuilder(32768));
    private record DrawEntry(List<TrailHistory.Sample> samples,List<List<TrailHistory.Point>> sections,
                             SlashTrail material,SlashEffect effect,int sequence,double cutStart,double cutEnd,
                             double now,Matrix4f pose,Matrix4f projection) {}
    private static final List<DrawEntry> PENDING=new ArrayList<>();
    private static Matrix4f worldInverse = new Matrix4f();
    private static Matrix4f worldProjection = new Matrix4f();
    private static Vec3 camera = Vec3.ZERO;
    private static Object level;
    private static final class State {
        final TrailHistory history = new TrailHistory();
        int sequence; double lastTime = Double.NaN; Matrix4f oldPose;
        Vec3 origin; AnchorProfile.View view; SlashTrail material; SlashEffect effect; double cutStart,cutEnd;
    }
    private TrackedSlashTrails() {}
    public static void clear() { STATES.clear(); BONES.clear(); FRAMES.clear(); SCOPES.clear(); PENDING.clear(); SlashAirRefraction.clear(); }
    public static BoneTrail boneTrail(LivingEntity owner, SlashTrail material, SlashEffect effect,
                                      double minSpeed, double graceTicks) {
        return BONES.computeIfAbsent(owner, key ->
                new BoneState(new BoneTrail(minSpeed, graceTicks), material, effect)).trail;
    }
    public static void clearBoneTrail(LivingEntity owner) { BONES.remove(owner); }
    public static void clear(AbstractClientPlayer player) { STATES.remove(player); FRAMES.remove(player); }
    public static void publishFrame(LivingEntity entity,ItemStack stack,ItemDisplayContext context,Matrix4f modelPose){
        if(!(entity instanceof AbstractClientPlayer player)||HeldItemOutlineRenderer.isCaptureActive()||ShaderPackDetector.isShadowPass())return;
        var active=SlashClient.active(player);
        if(active==null||!ItemStack.isSameItem(stack,active.visual().stack()))return;
        var pair=FRAMES.computeIfAbsent(player,p->new SolvedFrame[2]);
        pair[context.firstPerson()?0:1]=new SolvedFrame(context,active.visual().sequence(),player.tickCount+Minecraft.getInstance().getFrameTime(),new Matrix4f(modelPose));
    }
    public static void begin(LivingEntity entity, ItemStack stack, ItemDisplayContext context) {
        boolean first = context.firstPerson();
        // A sentinel also shields a parent scope from nested item/effect rendering.
        Scope scope = new Scope(null,stack,context,first);
        if (entity instanceof AbstractClientPlayer player && stack.getItem() instanceof ISlashWeapon
                && handMatches(player, context)
                && !HeldItemOutlineRenderer.isCaptureActive() && (first || context==ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND))
            scope = new Scope(player,stack,context,first);
        SCOPES.push(scope);
    }

    /**
     * 采样只认“这一刀真正出自的那只手”：默认是主手，双持交替时可能是副手。
     * 左／右手显示上下文与主手相反时，只要当前挥砍用的是副手就算匹配。
     */
    private static boolean handMatches(AbstractClientPlayer player, ItemDisplayContext context) {
        boolean leftContext = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        boolean mainArmLeft = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT;
        var active = SlashClient.active(player);
        boolean offHand = active != null && active.visual().hand() == net.minecraft.world.InteractionHand.OFF_HAND;
        return leftContext == (offHand ? !mainArmLeft : mainArmLeft);
    }
    public static void finish() {
        if (SCOPES.isEmpty()) return;
        SCOPES.pop();
    }
    public static void capture(ItemStack stack, ItemDisplayContext context, PoseStack poses) {
        if (SCOPES.isEmpty() || HeldItemOutlineRenderer.isCaptureActive() || ShaderPackDetector.isShadowPass() || !ItemSlashAnimation.trailsEnabled()) return;
        Scope scope = SCOPES.peek();
        if (scope.player==null || scope.context!=context || scope.stack!=stack) return;
        var active = SlashClient.active(scope.player); var profile = AnchorProfiles.get(stack);
        if (active==null || profile==null || active.visual().trail().renderer().equals(SlashTrail.NONE)) return;
        var view = scope.first ? profile.firstPerson() : profile.thirdPerson();
        if (!view.enabled()) return;
        Minecraft mc = Minecraft.getInstance();
        double now = scope.player.tickCount + mc.getFrameTime();
        double elapsed = now-active.startTick(), progress=elapsed/active.visual().animationTicks();
        // 原版攻击模式下物品姿态由原版挥手动画驱动：直接用原版 attackAnim 作为采样窗口进度，
        // 记录下来的就是原版弧度；挥手结束后 attackAnim 归零，自然停止追加而保留历史淡出。
        if (active.vanilla()) progress = scope.player.getAttackAnim(mc.getFrameTime());
        State[] pair = STATES.computeIfAbsent(scope.player,p->new State[2]); int index=scope.first?0:1;
        State state=pair[index];
        if(state==null || state.sequence!=active.visual().sequence()) {
            state=new State();state.sequence=active.visual().sequence();state.origin=camera;pair[index]=state;
        }
        state.view=view;state.effect=SlashEffects.get(stack);
        var base=active.visual().trail();var effect=state.effect;
        var renderer=effect.renderer().equals("inherit")?base.renderer():effect.renderer().equals("texture")?SlashTrail.TEXTURE:SlashTrail.SHADER;
        state.material=new SlashTrail(renderer,net.minecraft.resources.ResourceLocation.parse(effect.texture()),effect.tint(base.color()),base.width(),base.radius(),(int)Math.ceil(effect.lifetimeTicks()));
        state.history.prune(now,effect.lifetimeTicks());
        // 原版 attackAnim 比“挥手开始 tick”晚 1 tick 才从 0 开始插值；时间戳同步补偿，
        // 让着色器前沿/贴图 u 与原版采样点对应。自定义动画仍沿用原公式。
        double timeOffset = active.vanilla() ? 1.0 : 0.0;
        state.cutStart=active.startTick()+timeOffset+active.visual().animationTicks()*view.start();
        state.cutEnd=active.startTick()+timeOffset+active.visual().animationTicks()*view.end();
        if(progress<view.start() || progress>view.end()) { state.oldPose=null;return; }
        if(Double.isFinite(state.lastTime) && now<=state.lastTime+1e-6) return;
        Matrix4f matrix=new Matrix4f(poses.last().pose());
        var frames=active.vanilla()?null:FRAMES.get(scope.player);
        var solved=frames==null?null:frames[index];
        if(solved!=null&&solved.context==context&&solved.sequence==state.sequence&&Math.abs(solved.time-now)<1e-6)
            matrix.set(solved.modelPose);
        Vec3 offset=camera.subtract(state.origin);
        if(scope.first) {
            matrix=TrailWorldTransform.fromHand(matrix,com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix(),worldProjection,
                    worldInverse,new Vector3f((float)offset.x,(float)offset.y,(float)offset.z));
        }else {
            matrix = new Matrix4f().translation((float)offset.x,(float)offset.y,(float)offset.z).mul(worldInverse).mul(matrix);
        }
        int steps=state.oldPose==null || now-state.lastTime>2.5 ? 1 : TrailSampling.steps(state.oldPose,matrix,view.points(),now-state.lastTime,view.subdivisions());
        if(state.oldPose!=null && now-state.lastTime>2.5) {state.history.clear();state.oldPose=null;}
        // A discontinuity must be rejected before interpolation, or subdividing would hide a teleport.
        if(state.oldPose!=null && transformed(view,matrix).stream().anyMatch(p->!Double.isFinite(p.x()+p.y()+p.z()))) {state.history.clear();state.oldPose=null;return;}
        if(state.oldPose!=null) {
            var before=transformed(view,state.oldPose);var after=transformed(view,matrix);
            for(int i=0;i<before.size();i++) if(before.get(i).distance(after.get(i))>view.maxDistance()) {state.history.clear();state.oldPose=null;steps=1;break;}
        }
        for(int i=1;i<=steps;i++) {
            float t=i/(float)steps;
            Matrix4f sample=state.oldPose==null?matrix:TrailTransforms.interpolate(state.oldPose,matrix,t);
            double time=state.oldPose==null?now:state.lastTime+(now-state.lastTime)*t;
            state.history.append(time,transformed(view,sample),view.maxDistance(),view.maxSamples());
        }
        state.oldPose=matrix;state.lastTime=now;
    }
    private static List<TrailHistory.Point> transformed(AnchorProfile.View view,Matrix4f matrix) {
        List<TrailHistory.Point> points=new ArrayList<>();
        for(Vector3f anchor:view.points()) {Vector3f p=matrix.transformPosition(new Vector3f(anchor).div(16));points.add(new TrailHistory.Point(p.x,p.y,p.z));}
        return points;
    }
    @SubscribeEvent public static void world(RenderLevelStageEvent event) {
        if(ShaderPackDetector.isShadowPass())return;
        Minecraft mc=Minecraft.getInstance();
        if(level!=mc.level) {clear();level=mc.level;}
        if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_SKY) {
            worldInverse=new Matrix4f(event.getPoseStack().last().pose()).invert();camera=event.getCamera().getPosition();
            worldProjection=new Matrix4f(com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix());
        }
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        PENDING.clear();
        prepareBoneTrails(event, mc);
        if(!ItemSlashAnimation.trailsEnabled())return;
        for(var entry:List.copyOf(STATES.entrySet())) {
            var player=entry.getKey();State[] pair=entry.getValue();
            if(player.level()!=mc.level || SlashClient.active(player)==null){STATES.remove(player);continue;}
            boolean first=player==mc.player&&mc.options.getCameraType().isFirstPerson();
            pair[first?1:0]=null;State state=pair[first?0:1];if(state==null)continue;
            PoseStack poses=event.getPoseStack();poses.pushPose();
            Vec3 offset=state.origin.subtract(event.getCamera().getPosition());poses.translate(offset.x,offset.y,offset.z);
            prepare(state,player.tickCount+event.getPartialTick(),poses);poses.popPose();
        }
    }
    private static void prepareBoneTrails(RenderLevelStageEvent event, Minecraft mc) {
        if (BONES.isEmpty() || mc.level == null) return;
        double now = mc.level.getGameTime() + (double) event.getPartialTick();
        Vec3 eye = event.getCamera().getPosition();
        var iterator = BONES.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            LivingEntity owner = entry.getKey();
            if (owner == null || owner.level() != mc.level || !owner.isAlive() || owner.isInvisible()) {
                iterator.remove();
                continue;
            }
            BoneState state = entry.getValue();
            var samples = state.trail.samples(now, state.effect.lifetimeTicks());
            if (samples.size() < 2 || SlashTrailShaders.shader == null) continue;
            var origin = state.trail.origin();
            Matrix4f matrix = new Matrix4f(RenderSystem.getModelViewMatrix())
                    .mul(event.getPoseStack().last().pose())
                    .translate((float)(origin.x() - eye.x), (float)(origin.y() - eye.y), (float)(origin.z() - eye.z));
            enqueue(samples, state.material, state.effect, owner.getId(), samples.get(0).time(),
                    samples.get(samples.size() - 1).time(), now, matrix);
        }
    }

    /**
     * 原版攻击模式的粒子刀光用：返回当前视角最近的物品锚点历史（世界坐标）。
     * 第一、第三人称各自独立采样，与原版物品渲染矩阵同源，不额外推算弧线。
     */
    public record WorldSample(double time, List<Vec3> points) {}
    public static List<WorldSample> worldSamples(AbstractClientPlayer player, boolean first) {
        State[] pair = STATES.get(player);
        State state = pair == null ? null : pair[first ? 0 : 1];
        if (state == null || state.origin == null) return List.of();
        List<WorldSample> out = new ArrayList<>();
        for (TrailHistory.Sample sample : state.history.samples()) {
            List<Vec3> points = new ArrayList<>(sample.points().size());
            for (TrailHistory.Point p : sample.points()) {
                points.add(state.origin.add(p.x(), p.y(), p.z()));
            }
            out.add(new WorldSample(sample.time(), List.copyOf(points)));
        }
        return List.copyOf(out);
    }
    private static void prepare(State state,double now,PoseStack poses) {
        if(state.view==null)return;
        state.history.prune(now,state.effect.lifetimeTicks());var samples=state.history.samples();if(samples.size()<2)return;
        var material=state.material;
        if(SlashTrailRenderers.hasRenderer(material.renderer()))return;
        if(!material.renderer().equals(SlashTrail.TEXTURE) && !material.renderer().equals(SlashTrail.SHADER))return;
        if(material.renderer().equals(SlashTrail.SHADER) && SlashTrailShaders.shader==null)return;
        Matrix4f matrix=new Matrix4f(RenderSystem.getModelViewMatrix()).mul(poses.last().pose());
        enqueue(samples, material, state.effect, state.sequence, state.cutStart, state.cutEnd, now, matrix);
    }
    private static void enqueue(List<TrailHistory.Sample> samples, SlashTrail material, SlashEffect effect,
                                int sequence, double start, double end, double now, Matrix4f matrix) {
        var sections = TrailRibbonGeometry.sections(samples, effect.width(), effect.curvature(), effect.stability());
        PENDING.add(new DrawEntry(samples, sections, material, effect, sequence, start, end, now,
                matrix, new Matrix4f(worldProjection)));
    }
    /** Both passes consume the same immutable frame. Copy clean world color BEFORE drawing light. */
    public static void renderDeferred() {
        if(PENDING.isEmpty())return;
        if(Minecraft.getInstance().level==null){PENDING.clear();SlashAirRefraction.clear();return;}
        Matrix4f projection=new Matrix4f(RenderSystem.getProjectionMatrix());
        var model=RenderSystem.getModelViewStack();model.pushPose();model.setIdentity();RenderSystem.applyModelViewMatrix();
        LateOutlineRenderState.prepareMainTargetPass();
        try {
            for(var entry:PENDING)SlashAirRefraction.enqueue(entry.sections,entry.samples,entry.pose,entry.projection,entry.effect,entry.now,
                    entry.cutStart,entry.cutEnd,(entry.material.color()>>>24)/255F*entry.effect.opacity());
            SlashAirRefraction.renderAll();
            for(var entry:PENDING){RenderSystem.setProjectionMatrix(entry.projection,VertexSorting.DISTANCE_TO_ORIGIN);draw(entry);}
        } finally {
            PENDING.clear();model.popPose();RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection,VertexSorting.DISTANCE_TO_ORIGIN);LateOutlineRenderState.finishMainTargetPass();
        }
    }
    private static void draw(DrawEntry state) {
        var samples=state.samples;double now=state.now;var material=state.material;
        PoseStack poses=new PoseStack();poses.last().pose().set(state.pose);
        if(material.renderer().equals(SlashTrail.SHADER)){
            var shader=SlashTrailShaders.shader;var e=state.effect;
            shader.safeGetUniform("TrailTime").set((float)((now%24000)/20));
            shader.safeGetUniform("TrailShape").set(e.coreWidth(),e.fill(),e.glow(),e.noise());
            float front = (float) Math.max(0, Math.min(1, (now-state.cutStart) / Math.max(.001, state.cutEnd-state.cutStart)));
            shader.safeGetUniform("TrailStyle").set(e.brightness(),e.flowSpeed(),e.tailPower(),front);
        }
        VertexConsumer vertices=BUFFERS.getBuffer(material.renderer().equals(SlashTrail.SHADER)?SlashTrailRenderType.shader():SlashTrailRenderType.texture(material.texture()));
        int color=material.color();float r=((color>>16)&255)/255F,g=((color>>8)&255)/255F,b=(color&255)/255F,opacity=(color>>>24)/255F*state.effect.opacity();
        if(material.renderer().equals(SlashTrail.TEXTURE)){r=Math.min(1,r*state.effect.brightness());g=Math.min(1,g*state.effect.brightness());b=Math.min(1,b*state.effect.brightness());}
        double oldest=state.cutStart,span=Math.max(.001,state.cutEnd-oldest);
        // Compute each shared section once so adjacent cells have no cracks or twisted normals.
        var sections=state.sections;
        double first=samples.get(0).time(),last=samples.get(samples.size()-1).time();
        for(int i=0;i<samples.size()-1;i++) {
            var a=samples.get(i);var z=samples.get(i+1);
            float u0=(float)((a.time()-oldest)/span),u1=(float)((z.time()-oldest)/span);
            float alpha0=opacity*TrailRibbonGeometry.fade(now-a.time(),state.effect.lifetimeTicks())*TrailSampling.edgeFade(a.time(),first,last);
            float alpha1=opacity*TrailRibbonGeometry.fade(now-z.time(),state.effect.lifetimeTicks())*TrailSampling.edgeFade(z.time(),first,last);
            var pa=sections.get(i);var pb=sections.get(i+1);
            for(int j=0;j<pa.size()-1;j++) {
                float v0=j/(float)(pa.size()-1),v1=(j+1)/(float)(pa.size()-1);
                vertex(vertices,poses,pa.get(j),r,g,b,alpha0,u0,v0);
                vertex(vertices,poses,pa.get(j+1),r,g,b,alpha0,u0,v1);
                vertex(vertices,poses,pb.get(j+1),r,g,b,alpha1,u1,v1);
                vertex(vertices,poses,pb.get(j),r,g,b,alpha1,u1,v0);
            }
        }
        if (state.effect.particles() > 0) sparks(state,samples,now,poses,r,g,b,opacity);
        BUFFERS.endBatch();
    }
    private static void sparks(DrawEntry state,List<TrailHistory.Sample> samples,double now,PoseStack poses,float r,float g,float b,float opacity) {
        var spark=BUFFERS.getBuffer(SlashTrailRenderType.texture(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("rotten_ruins","textures/effect/slash_spark.png")));
        long lastBucket=Long.MIN_VALUE;int count=0;
        for(int i=samples.size()-1;i>0&&count<(int)(28*state.effect.particles());i--) {
            var sample=samples.get(i);long bucket=(long)Math.floor(sample.time()*4);if(bucket==lastBucket)continue;lastBucket=bucket;
            if(state.effect.particles()==0)return;
            long hash=(bucket*73428767L+state.sequence*912931L)&0x7fffffff; if(hash%3==0)continue;count++;
            double age=now-sample.time(),life=Math.min(5,state.effect.lifetimeTicks());if(age>life)continue;
            var before=samples.get(i-1);float along=.5F+(hash%47)/100F;
            var root=sample.points().get(0);var tip=sample.points().get(sample.points().size()-1);
            var old=before.points().get(before.points().size()-1);
            Vector3f velocity=new Vector3f((float)(tip.x()-old.x()),(float)(tip.y()-old.y()),(float)(tip.z()-old.z()));
            if(velocity.lengthSquared()>1e-8)velocity.normalize().mul(.025F);
            Vector3f center=new Vector3f((float)(root.x()+(tip.x()-root.x())*along),(float)(root.y()+(tip.y()-root.y())*along),(float)(root.z()+(tip.z()-root.z())*along)).fma((float)age,velocity);
            center.y+=(float)(age*.006);float size=(.022F+(hash%7)*.0035F)*(1-(float)(age/life)*.6F);
            Vector3f right=new Vector3f(size,0,0),up=new Vector3f(0,size,0);
            var rotation=Minecraft.getInstance().gameRenderer.getMainCamera().rotation();right.rotate(rotation);up.rotate(rotation);
            float alpha=opacity*.85F*TrailRibbonGeometry.fade(age,life);
            for(int k=0;k<4;k++) {
                float x=k==0||k==3?-1:1,y=k<2?-1:1;
                Vector3f p=new Vector3f(center).fma(x,right).fma(y,up);
                vertex(spark,poses,new TrailHistory.Point(p.x,p.y,p.z),r,g,b,alpha,x<0?0:1,y<0?0:1);
            }
        }
    }
    private static void vertex(VertexConsumer v,PoseStack poses,TrailHistory.Point p,float r,float g,float b,float a,float u,float w) {
        v.vertex(poses.last().pose(),(float)p.x(),(float)p.y(),(float)p.z()).color(r,g,b,a).uv(u,w).endVertex();
    }
}
