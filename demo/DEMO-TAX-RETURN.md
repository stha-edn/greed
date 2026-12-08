# Demo: ITR12 tax return simulation

Figures for the **Tax → Tax return (ITR12)** simulator, for the demo persona
**Lerato Demo** (the same person as `greed-demo-payslip-november-2026.pdf`).
All names and figures are made up.

Tax year: **2025/26** (1 March 2025 – 28 February 2026, the 2026 year of assessment).
Expected result: **refund of about R11,509**.

## What to type in

| Field | Value | Why |
|---|---|---|
| Gross Annual Income | **361800** | R30,000 × 12, plus R150 × 12 group life benefit |
| Interest Earned | **26000** | R2,200 above the tax-free R23,800 |
| Other Taxable Income | 0 | |
| Age | **32** | |
| Total PAYE Paid | **49597** | What the employer withheld (PAYE taxed 80% of the travel allowance) |
| Medical Aid Contributions p/m | **1850** | |
| Medical Aid Dependants | **1** | |
| Out-of-pocket Medical Expenses | **8000** | |
| Disability in the family? | No | |
| Pension / Provident p/a | **27000** | R2,250 × 12, from the payslip |
| Retirement Annuity p/a | **24000** | R2,000 a month paid personally |
| Travel Allowance p/a | **36000** | R3,000 a month |
| Travel logbook kept? | **Yes** | |
| Car's value incl. VAT | **250000** | |
| Total kilometres | **25000** | |
| Business kilometres | **5000** | |

## What it should show

| Line | Amount |
|---|---|
| Business travel deduction (logbook) | about R29,664 (R5.93 a km × 5,000 km) |
| Travel allowance taxed | about R6,336 of R36,000 |
| Interest above the tax-free amount | R2,200 |
| Retirement deduction (pension + RA) | R51,000 (under the 27.5% limit) |
| Taxable income | about R319,336 |
| Gross tax | about R64,059 |
| Primary rebate | (R17,235) |
| Medical aid tax credit | (R8,736): R728 a month × 12 |
| Additional medical credit | R0: costs are below 7.5% of taxable income |
| **Net tax** | **about R38,088** |
| PAYE paid | R49,597 |
| **Refund** | **about R11,509** |

## Live changes to show

| Change | Refund becomes | Talking point |
|---|---|---|
| Logbook → **No** | about **R3,796** | "Keep your logbook: it's worth about R7,700 here." Without one, all of the allowance is taxed. |
| Retirement Annuity → **0** | about **R5,269** | "Her RA saves her about R6,240 in tax." |

Change the field back after each one.

## How the figures were worked out

SARS 2025/26 tables (in `resources/config/tax_returns.edn`):

- Brackets: 18% up to R237,100; then R42,678 + 26% above R237,100 (up to R370,500).
- Primary rebate R17,235. Medical credit R364 a month for the member and first dependant.
- Retirement deduction: pension, provident and RA together, at most 27.5% of income and R350,000.
- Additional medical credit (under 65): 25% of (fees above 4× the medical credit + out-of-pocket costs), only above 7.5% of taxable income.
- Travel with a logbook: business km × (fixed cost ÷ total km + fuel + maintenance). R250,000 car band: R87,497 a year, 177.9c and 65.4c a km.
- Interest: first R23,800 a year tax-free (under 65).

PAYE paid assumes the employer taxed R361,800 + 80% of R36,000, less the R27,000 pension, with the medical credit: R49,597.

If the screen differs by more than a few rand, the code and this working disagree. Check before demoing.

## Next tax year

These figures are for 2025/26. When `tax_returns.edn` moves to the 2026/27 tables, rework the expected results.
