(ns com.greed.payslip-test
  (:require [clojure.test :refer [deftest is testing]]
            [com.core :as c]
            [com.greed.utilities.payslip :as payslip]
            [com.greed.utilities.tax :as tax]))

(defn- close? [a b] (< (Math/abs (- (double a) (double b))) 0.01))

;; Worked by hand from the 2026/27 tables (config/tax.edn):
;; R360,000 a year is in the 26% bracket: 44,118 + 26% over 245,100, less
;; the primary rebate of 17,820.

(deftest salary-only-test
  (let [p (payslip/estimate {:gross 30000 :age 30} (c/get-tax-config))]
    (testing "PAYE on R30,000 a month"
      (is (close? 4681 (:paye p))))                ; (73,992 - 17,820) / 12
    (testing "UIF is 1% up to the R17,712 ceiling"
      (is (close? 177.12 (:uif p))))
    (is (close? 25141.88 (:take-home p)))))

(deftest deductions-from-salary-test
  (let [p (payslip/estimate {:gross 30000 :age 30 :pension 2250
                             :medical 2000 :dependants 1 :medical-from-salary? true
                             :others [{:name "Union" :amount 150} {:name "Blank" :amount 0}]}
                            (c/get-tax-config))]
    (testing "the pension lowers taxable income"
      (is (close? 27000 (:retirement-deduction p)))
      (is (close? 333000 (:taxable-annual p))))
    (testing "medical aid gives R376 a month each for you and your first dependant"
      (is (= 9024 (:medical-credit p))))
    (testing "PAYE after both"
      (is (close? 3344 (:paye p))))                ; (66,972 - 17,820 - 9,024) / 12
    (testing "other deductions come off the take-home pay only; empty ones are dropped"
      (is (= [{:name "Union" :amount 150}] (:others p)))
      (is (close? 22078.88 (:take-home p))))))

(deftest paid-personally-test
  (testing "medical aid paid personally: no credit through PAYE, and not off the payslip"
    (let [p (payslip/estimate {:gross 30000 :age 30 :pension 2250 :medical 2000 :dependants 1}
                              (c/get-tax-config))]
      (is (zero? (:medical-credit p)))
      (is (zero? (:medical p)))
      (is (close? 4096 (:paye p)))                 ; (66,972 - 17,820) / 12
      (is (close? 23476.88 (:take-home p)))))
  (testing "an RA paid personally does not change PAYE"
    (is (close? 4681 (:paye (payslip/estimate {:gross 30000 :age 30 :ra-annual 24000} (c/get-tax-config)))))))

(deftest limits-test
  (testing "the retirement deduction stops at R430,000 a year (2026/27)"
    (is (close? 430000 (:retirement-deduction (payslip/estimate {:gross 150000 :age 40 :ra-annual 600000 :ra-from-salary? true}
                                                           (c/get-tax-config))))))
  (testing "below the tax threshold: no PAYE, UIF still applies"
    (let [p (payslip/estimate {:gross 5000 :age 25} (c/get-tax-config))]
      (is (zero? (:paye p)))
      (is (close? 50 (:uif p)))
      (is (close? 4950 (:take-home p))))))

(deftest take-home-test
  (testing "the payslip amount wins when given"
    (is (= 21000 (payslip/take-home 21000 {:gross 30000 :age 30}))))
  (testing "otherwise the estimate, in whole rands"
    (is (= 25142 (payslip/take-home nil {:gross 30000 :age 30})))))

(deftest tax-year-values-test
  (testing "each year's medical credit and retirement cap come from its own config"
    (is (= 9024 (tax/medical-tax-credit 1 (c/get-tax-config))))
    (is (= 8736 (tax/medical-tax-credit 1 (c/get-tax-returns-config))))
    (is (= 350000 (tax/ra-deduction 2000000 500000 (c/get-tax-returns-config))))
    (is (= 430000 (tax/ra-deduction 2000000 500000 (c/get-tax-config))))))

(deftest taxable-benefits-test
  ;; R40,000 + R500 of benefits = R486,000 a year: 79,998 + 31% over 383,100,
  ;; less 17,820 = 94,077 (7,839.75 a month). Without them it is 7,684.75.
  (let [p (payslip/estimate {:gross 40000 :fringe 500 :age 30} (c/get-tax-config))]
    (testing "benefits are taxed"
      (is (close? 7839.75 (:paye p))))
    (testing "but not paid out: the take-home pay is from the cash salary"
      (is (close? (- 40000 7839.75 177.12) (:take-home p))))))
