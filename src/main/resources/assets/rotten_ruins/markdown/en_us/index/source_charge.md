# Source Charge

> Gewuyuan archive · formal record on the source charge. Conclusions marked "observed" are supported by instrument readings; those marked "inferred" are model extrapolations, not yet independently verified.

The source charge is the quantised excitation of the potential field — the form potential takes when it exists in indivisible units. One unit is one particle, hereafter "charge particle".

## Microscopic model

A particle is fully described by five parameters:

- **charge q** — an integer, indivisible;
- **center frequency fc** — which school it belongs to;
- **bandwidth B** — the pass band centred on fc, i.e. coherence length;
- **gain G** — particle density per unit volume;
- **phase φ** — only two values, positive or inverted.

(inferred) The particle itself is invisible. It does not glow, does not warm, and produces no locally measurable effect. It shows itself only after accumulation, as intensity, infusion, or crystallisation.

## Observable properties

- Potential level reads in three steps only: high, middle, low (field meter).
- Along a source wire, intensity falls one step every 4 blocks, capped at 15 and floored at 1:

```text
Phi(d) = max(1, Phi0 - floor(d / 4))
```

- The filter confines broadband input to the window [fc - B/2, fc + B/2]; output is non-zero only when the window falls inside a school band.
- The collector accumulates in integer counts; 3000 work units fill one bottle.
- Crystallisation needs 8 phase-locked (zero phase difference) particles of one window, around one source plate, to form that school's mana plate.

## Seven windows

Void 0–1 (inverted) | Mysterious 0–1 | Death 2–3 | Nature 3–4 | Water 5–6 | Fire 7–8 | Light 9–10.

Infusion rate is approximately:

```text
n' = max(1, I * (a + b * G) / c)
```

where I is circuit intensity, a = 10, c = 60; b is uncalibrated, known only to rise with G.

## Cancellation

Particles of opposite phase sum to zero. Extracting from an inverted well therefore requires the phase to be flipped first, else the yield is zero — the reason the Void window demands inversion.

## Observation

![Source charge, micrograph](rotten_ruins:markdown/images/source_charge_micro.png)

Figure 1: charge particles on a source-sand substrate. Field 3.2 × 2.4 blocks, magnification 10000×; the depth of field is shallow, sharp only in the middle band, indicating the particles sit near the instrument's resolution limit.

## Open questions

- Whether the particle is an excitation or an entity — the two accounts currently make identical predictions;
- Whether a second flippable degree of freedom exists beyond phase;
- Why the attenuation length is exactly 4 blocks.
