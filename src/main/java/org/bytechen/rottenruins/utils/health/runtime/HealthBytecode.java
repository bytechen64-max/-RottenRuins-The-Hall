package org.bytechen.rottenruins.utils.health.runtime;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Bounded class snapshot from the MeXin transform stage, before its own hooks. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface HealthBytecode {
    String value();
}
