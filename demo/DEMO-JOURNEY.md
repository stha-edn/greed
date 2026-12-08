# greed demo journey

About 10 minutes. Personal side first (about 7 min), then the business side (about 3 min).
The three sample files are in this folder. All names and figures in them are made up.

| File | Use it at |
|---|---|
| `greed-demo-payslip-november-2026.pdf` | Step 3 (Payslip) |
| `greed-demo-statement-november-2026.pdf` | Step 5 (Statements, FNB) |
| `greed-demo-business-statement-november-2026.pdf` | Step 9 (business Statements, Standard Bank) |

## Before the demo

- [ ] Deploy the latest commit. The payslip fix must be live, or the gym line reads as R3,555.
- [ ] Make a fresh account (a new email). Do not demo on your own account: it shows your real figures.
- [ ] Start the 14-day trial on the fresh account, so Premium and Business features are open.
- [ ] Put the three PDFs where the browser can upload them (Desktop or Downloads).
- [ ] Sign in on your phone too, for step 8.
- [ ] Close other tabs. Zoom the browser to 110–125% for the room.

## Personal side

### 1. The landing page (30 s)
Open mygreed.co.za.
- Say: "One question first: what does SARS take, and where does the rest go?"
- Scroll once to show the Tax, Payslip and Statements cards. Do not read them out.

### 2. Sign in → Tax (30 s)
Sign in. greed opens on **Tax**, not on a dashboard.
- Say: "Tax is the centre. Everything else feeds it."
- The hero is empty. It asks for a payslip. That is the next step.

### 3. Upload the payslip (1 min 30 s)
Go to **Payslip** → upload `greed-demo-payslip-november-2026.pdf`.

Expected:
- Gross pay **R30,000**, take-home **R21,945**
- Pension R2,250, medical aid R1,850 (from salary), gym R395 as another deduction, group life R150 as a fringe benefit
- Every field shows a **From payslip** badge

Show the edit:
- Change one figure (for example pension to 2,500). The badge changes to **Edited · payslip said R2,250**.
- Click **Undo**. The payslip figure comes back.
- Say: "greed reads it, but you stay in control, and it shows what you changed."
- Click **Save**.

The PDF is read in memory and never stored.

### 4. Back to Tax (1 min 30 s)
Open **Tax**.
- Hero: PAYE about **R3,383 a month**, labelled "From your November - 2026 payslip".
- Say: "greed works out the PAYE on the SARS 2026/27 tables and checks it against the payslip."
- Point at the three numbers under the hero: take-home, what the deductions save, tax for the year.
- Scroll to **Your tax return** (ITR12): refund or owing, and the filing deadline.
  To run a return, use the figures in `DEMO-TAX-RETURN.md` (refund of about R11,509).
- Scroll to **Try other numbers**: the calculators. Do not open them unless asked.

### 5. Upload a bank statement (1 min 30 s)
Go to **Statements**. Save a bank account if asked (it sits above the upload).
Upload `greed-demo-statement-november-2026.pdf` (FNB layout).

Expected:
- November 2026, 19 lines, no warnings (greed checks its read against the statement's own totals)
- Money in about **R22,295** (salary and one payment from a friend)
- The R3,000 transfer to savings is left out of spending
- Say: "greed reads every line, then keeps only the totals. The statement itself is not kept."

### 6. Budget (30 s)
Open **Budget**.
- The salary strip at the top comes from the payslip: one place for salary and deductions.
- Point at "Not in your budget": spending on the statement that no budget item covers.

### 7. Home (30 s)
Open **Home**.
- Say: "Home is the one-glance summary: take-home, the PAYE check and what was spent, then what is next: the ITR12 deadline and payday."

### 8. Phone (30 s)
Show the same account on your phone.
- Bottom bar: Home, Tax, Payslip, Statements, Budget. More is in the menu.
- The hero figures stack as rows on a phone.

## Business side

### 9. Add a business and upload its statement (2 min)
Open the profile switcher (**Continue as**) → **Add a business**.
- Name: `Demo Design Studio`. Type: **(Pty) Ltd**.
- In the business **Settings**: tick **The business is registered for VAT**, VAT number `4123456789`, VAT period **B**. Save.

Go to **Statements** → upload `greed-demo-business-statement-november-2026.pdf` (Standard Bank layout).
- Say: "A different bank, the same upload."
- Money in **R57,500** from three client invoices.
- greed sorts the costs: rent, software (Google Workspace, Adobe, Google Ads), the SARS VAT payment and bank fees each go to their own group.
- The R5,000 to the tax savings account is a transfer, not spending.

### 10. Business Tax and VAT (1 min)
Open **Tax**: company tax for the year, the next SARS date and VAT, on one card.
Open **VAT**: VAT from the statement, as VAT on money in (about R7,500 on R57,500) less VAT on costs.
- Say: "Same idea as the personal side: one card that says what SARS will want, and when."

Switch back to **Personal** to end. Switching takes one click.

## Close (30 s)
- "Payslip in, tax checked. Statement in, money sorted. For you and your business."
- "Nothing is stored: payslips and statements are read in memory."

## If something goes wrong

| Problem | What to do |
|---|---|
| Payslip gym line shows R3,555 | The latest commit is not deployed. Say "a known fix" and edit the field to 395. It shows the Edited badge, which is part of the demo anyway. |
| "Businesses are part of the Business plan" | The trial is not started. Click **Start free trial**. |
| VAT tab is missing | The business is not marked VAT registered. Set it in business Settings. |
| VAT says "No statement months in this period" | November is not in the VAT period you chose. Change the VAT period in Settings, or show the business Statements page instead. |
| A statement shows a warning | Say "greed checks itself against the bank's totals and tells you when it doesn't match." Move on. |
