(ns com.greed.payslips-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [com.greed.payslips.core :as payslips]
            [com.greed.payslips.generic :as generic]
            [com.greed.payslips.payspace :as payspace]))

;; A made-up PaySpace payslip, as PDFBox gives its text (sorted by position:
;; the right-hand column shares lines with the left one). Fake figures.
(def sample
  (str/join "\n"
            ["Confidential Payslip Fold Line"
             "Company Name : Example Holdings (Pty) Ltd Run: March - 2026"
             "Income Qty Current Tax Code YTD Amount"
             "Basic Pay 173.33 40,000.00 3601 40,000.00"
             "Overtime 10.00 2,500.00 3607 2,500.00"
             "Total Earnings 183.33 42,500.00"
             "Deductions Balance Current Tax Code YTD Amount"
             "Tax Paid 7,000.00 4102 7,000.00"
             "UIF Employee 177.12 4141 177.12"
             "Pension Fund 3,000.00 4001 3,000.00"
             "Medical Aid 2,400.00 4005 2,400.00"
             "Retirement Annuity 1,000.00 4006 1,000.00"
             "Income Protection 300.00 900.00"
             "Staff Loan 4,500.00 500.00 500.00"
             "Total Deductions 14,377.12"
             "Net Pay 28,122.88"
             "Package Structure Breakdown Amount Company Contributions Current Tax Code YTD Amount"
             "Basic Pay 40,000.00 Group Cover (ER) 200.00 200.00"
             "Fringe Benefits / Personal Current Tax Code YTD Amount UIF Employer 177.12 4141 177.12"
             "Total CC's 377.12"
             "Group Cover Fringe Benefit 200.00 3801 200.00 Leave Accrual Balance"
             "Medical Aid Employer 1,200.00 3810 1,200.00"
             "Total Fringe Benefits 1,400.00 Annual Leave 1.25 10.00"]))

(deftest payspace-test
  (let [p (payspace/read-text sample)]
    (testing "everything earned this month is the gross"
      (is (= 42500.0 (:gross p))))
    (testing "deductions are told apart by their SARS code"
      (is (= [7000.0 177.12 3000.0 2400.0 1000.0]
             ((juxt :paye :uif :pension :medical :ra) p))))
    (testing "deductions without a known code are other deductions; a loan's balance is not its amount"
      (is (= [{:name "Income Protection" :amount 300.0} {:name "Staff Loan" :amount 500.0}] (:others p))))
    (testing "taxable benefits are the 38xx lines, not company contributions or leave"
      (is (= 1400.0 (:fringe p))))
    (is (= 28122.88 (:net-pay p)))
    (is (= "March - 2026" (:run p)))
    (testing "it adds up"
      (is (< (Math/abs (- (:gross p) (:paye p) (:uif p) (:pension p) (:medical p) (:ra p)
                          (reduce + (map :amount (:others p))) (:net-pay p)))
             0.01)))))

(deftest not-a-payslip-test
  (is (= {:error :not-a-payslip} (payspace/read-text "Statement period 1 March to 31 March\nBalance 1,000.00")))
  (is (= {:error :not-pdf} (payslips/read-payslip-pdf (.getBytes "not a pdf")))))

(deftest ->form-test
  (let [current {:payday 25 :dependants 2 :medical 0 :medical-from-salary? false
                 :ra-annual 6000 :ra-from-salary? false}]
    (testing "a payslip fills the form; payday and dependants stay"
      (is (= {:salary 42500 :payday 25 :pension 3000 :fringe 1400 :medical 2400 :dependants 2
              :medical-from-salary? true :ra-annual 12000 :ra-from-salary? true
              :others [{:name "Income Protection" :amount 300} {:name "Staff Loan" :amount 500}]
              :take-home 28123
              :payslip {:run "March - 2026" :salary 42500 :pension 3000 :fringe 1400 :medical 2400
                        :ra-annual 12000 :take-home 28123 :paye 7000.0 :uif 177.12
                        :others [{:name "Income Protection" :amount 300} {:name "Staff Loan" :amount 500}]}}
             (payslips/->form (payspace/read-text sample) current))))
    (testing "an RA not on the payslip is kept, as paid personally"
      (is (= [6000 false]
             ((juxt :ra-annual :ra-from-salary?)
              (payslips/->form (dissoc (payspace/read-text sample) :ra) current)))))))

;; ---------------------------------------------------------------------------
;; Any other payslip: made-up layouts in the shapes other payroll systems
;; print. Fake names and figures.

(def ^:private sap-style
  ;; one column, decimal commas, thousands grouped with a space, employer
  ;; and year-to-date lines that must be left out
  (str/join "\n"
            ["Remuneration Statement"
             "Period 11.2026 November 2026"
             "Personnel No 00012345 Name A N Other"
             "Payments Amount"
             "Basic Salary 38 500,00"
             "Car Allowance 4 000,00"
             "Gross Pay 42 500,00"
             "Deductions"
             "PAYE Tax 7 000,00"
             "UIF Employee Contribution 177,12"
             "Example Pension Fund Employee 3 000,00"
             "Medical Aid Employee 2 400,00"
             "Union Fees 120,00"
             "Total Deductions 12 697,12"
             "Net Pay 29 802,88"
             "Employer Contributions"
             "Pension Fund Employer 3 400,00"
             "UIF Employer 177,12"
             "Gross Pay YTD 382 500,00 Tax YTD 63 000,00"]))

(def ^:private two-columns
  ;; earnings and deductions side by side, so they share lines
  (str/join "\n"
            ["Employee: Jane Sample Pay Date: 25/11/2026 Period: November 2026"
             "Earnings Deductions"
             "Basic Salary 25,000.00 PAYE 2,950.00"
             "Overtime 1,200.00 UIF 177.12"
             "Commission 3,800.00 Provident Fund 1,875.00"
             "Total Earnings 30,000.00 Total Deductions 5,002.12"
             "Net Pay 24,997.88"
             "Year-to-date: Taxable earnings 270,000.00 Tax 26,550.00"]))

(def ^:private bare
  ;; no total deductions, rand signs
  (str/join "\n"
            ["Payslip" "Salary R 20 000.00" "Gross salary R20,000.00" "PAYE R2,163.00"
             "UIF R177.12" "Net salary R17,659.88" "Month: October 2026"]))

(defn- about= [a b] (< (Math/abs (- (double a) (double b))) 0.01))

(deftest generic-reads-other-payslips
  (testing "one column, employer and year-to-date lines left out"
    (let [p (generic/read-text sap-style)]
      (is (about= 42500 (:gross p)))
      (is (about= 29802.88 (:net-pay p)))
      (is (= [7000.0 177.12 3000.0 2400.0 0.0] ((juxt :paye :uif :pension :medical :ra) p)))
      (testing "what it can't name is one other deduction"
        (is (= [{:name "Other deductions" :amount 120.0}] (:others p))))
      (is (= "November 2026" (:run p)))))
  (testing "two columns sharing lines"
    (let [p (generic/read-text two-columns)]
      (is (= [30000.0 24997.88 2950.0 177.12 1875.0 0.0]
             ((juxt :gross :net-pay :paye :uif :pension :medical) p)))
      (is (= [] (:others p)))))
  (testing "no total deductions: gross minus net is the room"
    (let [p (generic/read-text bare)]
      (is (= [20000.0 17659.88 2163.0 177.12] ((juxt :gross :net-pay :paye :uif) p)))
      (is (= "October 2026" (:run p)))))
  (testing "it adds up"
    (doseq [text [sap-style two-columns bare]
            :let [p (generic/read-text text)]]
      (is (about= (:net-pay p)
                  (- (:gross p) (:paye p) (:uif p) (:pension p) (:medical p) (:ra p)
                     (reduce + 0 (map :amount (:others p)))))))))

(deftest generic-needs-gross-and-net
  (is (= {:error :not-a-payslip} (generic/read-text "Statement period 1 March to 31 March\nBalance 1,000.00")))
  (is (= {:error :not-a-payslip} (generic/read-text "Net Pay 5,000.00"))))

(deftest read-text-picks-the-reader
  (testing "a PaySpace payslip keeps its own reader (named deductions, fringe benefits)"
    (is (= (payspace/read-text sample) (payslips/read-text sample))))
  (testing "anything else goes to the general reader"
    (is (about= 30000 (:gross (payslips/read-text two-columns))))))
