(ns com.greed.utilities.payslip
  "A monthly payslip from a gross salary and its deductions, the way an
   employer works it out: retirement contributions lower taxable income,
   medical aid gives a tax credit, UIF is 1% up to a ceiling, and other
   deductions come off the take-home pay only. Taxable benefits (fringe
   benefits, like employer-paid group cover) are taxed as income but never
   paid out, so they raise PAYE without adding to the take-home pay.

   A deduction lowers PAYE only when it is paid from the salary: the
   employer can only allow for what goes through payroll. Anything paid
   personally (an RA debit order, say) is given back when the return is
   filed, so it is left out of PAYE here."
  (:require [com.core :as c]
            [com.greed.utilities.tax :as tax]))

(defn- n [x] (if (number? x) (max 0 x) 0))

(defn estimate
  "The monthly payslip for:
     :gross                 gross monthly salary (all earnings)
     :fringe                taxable benefits, a month (not paid in cash)
     :age                   for the rebates (default 21)
     :pension               pension or provident fund, a month (always payroll)
     :medical               medical aid, your share, a month
     :dependants            medical aid dependants, excluding yourself
     :medical-from-salary?  medical aid is deducted on the payslip
     :ra-annual             retirement annuity contributions, a year
     :ra-from-salary?       the RA is deducted on the payslip
     :others                [{:name \"Union\" :amount 120} ...]
   Returns the lines of the payslip and :take-home, all in rands a month
   (doubles; round when showing)."
  ([payslip] (estimate payslip (c/get-tax-config)))
  ([{:keys [gross fringe age pension medical dependants medical-from-salary?
            ra-annual ra-from-salary? others]}
    config]
   (let [gross        (n gross)
         fringe       (n fringe)
         age          (or age 21)
         pension      (n pension)
         medical      (n medical)
         ra-monthly   (if ra-from-salary? (/ (n ra-annual) 12.0) 0.0)
         med-payroll  (if medical-from-salary? medical 0)
         annual-gross (* 12 (+ gross fringe))
         retirement   (tax/ra-deduction annual-gross (* 12 (+ pension ra-monthly)) config)
         taxable      (max 0 (- annual-gross retirement))
         tax-before   (:net-tax (tax/calculate-income-tax taxable age config))
         credit       (if (pos? med-payroll) (tax/medical-tax-credit (n dependants) config) 0)
         paye         (/ (max 0 (- tax-before credit)) 12.0)
         uif          (tax/uif gross config)
         others       (vec (for [{:keys [name amount]} others
                                 :when (pos? (n amount))]
                             {:name name :amount (n amount)}))
         other-total  (reduce + 0 (map :amount others))
         deductions   (+ paye uif pension med-payroll ra-monthly other-total)]
     {:gross        gross
      :fringe       fringe
      :paye         paye
      :uif          uif
      :pension      pension
      :medical      med-payroll
      :ra           ra-monthly
      :others       others
      :other-total  other-total
      :deductions   deductions
      :take-home    (max 0 (- gross deductions))
      ;; for showing how PAYE was worked out
      :taxable-annual       taxable
      :retirement-deduction retirement
      :medical-credit       credit})))

(defn take-home
  "The take-home pay greed uses: the payslip amount when the person gave one,
   otherwise the estimate. Whole rands."
  [payslip-amount payslip]
  (if (and (number? payslip-amount) (pos? payslip-amount))
    (int payslip-amount)
    (int (Math/round (double (:take-home (estimate payslip)))))))
