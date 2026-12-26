# AI benchmark report

2026-12-26, build sandbox: 2 CPU cores, no GPU. Two synthetic or test pictures, not shop photographs.

| Picture | Background removal | Label reading |
|---|---|---|
| 1200 x 1200 | 0.48 s | 0.16 s |
| 900 x 900 | 0.43 s | 0.10 s |

Not measured: the vision model (speed and accuracy), the RTX 3060 PC, accuracy of cut-outs and label reading on real
products (glass, brass, clutter, Kannada or Hindi labels). Blur and lighting thresholds are uncalibrated starting values.
