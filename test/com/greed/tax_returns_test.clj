(ns com.greed.tax-returns-test
  "The ITR12 simulator's rules, checked against worked examples done by hand
   from SARS's published 2026 year of assessment figures (1 March 2025 to
   28 February 2026)."
  (:require [clojure.test :refer [deftest is testing]]
            [com.core :as c]
            [com.greed.utilities.tax :as tax]))

(defn- about= [a b] (< (Math/abs (- (double a) (double b))) 0.01))

(deftest the-year-is-2026
  (let [cfg (c/get-tax-returns-config)]
    (testing "SARS's 2026 tables: rebates, thresholds, credits, cap"
      (is (= {:primary 17235 :secondary 9444 :tertiary 3145} (:rebates cfg)))
      (is (= 95750 (get-in cfg [:thresholds :under-65])))
      (is (= {:main 364 :additional 246} (:medical-credit cfg)))
      (is (= 350000 (get-in cfg [:retirement-deduction :cap]))))
    (testing "the tax-free threshold is where tax starts"
      (is (about= 0 (:net-tax (tax/calculate-income-tax 95750 30 cfg)))))))

(deftest pension-and-ra-share-one-deduction
  (let [cfg (c/get-tax-returns-config)]
    (testing "R360,000 income, R36,000 to a pension fund: all of it is deducted"
      ;; taxable R324,000: 42,678 + 26% of 86,900 = 65,272, less 17,235 = 48,037
      (let [ded (tax/ra-deduction 360000 36000 cfg)]
        (is (about= 36000 ded))
        (is (about= 48037 (:net-tax (tax/calculate-income-tax (- 360000 ded) 35 cfg))))))
    (testing "pension and RA together stop at 27.5% of income"
      (is (about= 99000 (tax/ra-deduction 360000 (+ 60000 60000) cfg))))
    (testing "and at R350,000"
      (is (about= 350000 (tax/ra-deduction 2000000 600000 cfg))))))

(deftest additional-medical-credit
  (let [cfg (c/get-tax-returns-config)
        mtc #(tax/medical-tax-credit % cfg)]
    (testing "the year's medical credit: R364 for you and the first dependant, R246 after"
      (is (= 4368 (mtc 0)))
      (is (= 8736 (mtc 1)))
      (is (= 11688 (mtc 2))))
    (testing "under 65: fees just above 4x the credit and costs under 7.5% of income give nothing"
      ;; fees 48,000 - 46,752 = 1,248, plus 20,000, less 7.5% of 400,000 = 30,000: below zero
      (is (about= 0 (tax/additional-medical-credit {:age 40 :medical-monthly 4000 :out-of-pocket 20000
                                                     :mtc (mtc 2) :taxable-income 400000}))))
    (testing "under 65: 25% of what is left above 7.5% of taxable income"
      ;; fees 60,000 - 17,472 = 42,528, plus 10,000, less 22,500 = 30,028; 25% = 7,507
      (is (about= 7507 (tax/additional-medical-credit {:age 40 :medical-monthly 5000 :out-of-pocket 10000
                                                        :mtc (mtc 0) :taxable-income 300000}))))
    (testing "65 or older: 33.3% of fees above 3x the credit, and 33.3% of costs, no 7.5% floor"
      ;; fees 36,000 - 26,208 = 9,792 -> 3,260.736; costs 5,000 -> 1,665
      (is (about= 4925.736 (tax/additional-medical-credit {:age 70 :medical-monthly 3000 :out-of-pocket 5000
                                                            :mtc (mtc 1) :taxable-income 300000}))))
    (testing "a disability in the family uses the 33.3% rule at any age"
      (is (about= 4925.736 (tax/additional-medical-credit {:age 40 :disability? true :medical-monthly 3000
                                                            :out-of-pocket 5000 :mtc (mtc 1)
                                                            :taxable-income 300000}))))))

(deftest travel-allowance
  (let [cfg (c/get-tax-returns-config)
        ded #(tax/travel-deduction % cfg)]
    (testing "without a logbook nothing is deducted: all of the allowance is taxed"
      (is (= 0 (ded {:allowance 72000 :logbook? false :vehicle-value 250000 :total-km 30000 :business-km 12000}))))
    (testing "with a logbook: business km x (fixed cost / total km + fuel + maintenance)"
      ;; R250,000 car: 87,497 / 30,000 = 2.9166 + 1.779 + 0.654 = R5.3496 a km; x 12,000 = 64,194.80
      (is (about= 64194.80 (ded {:allowance 72000 :logbook? true :vehicle-value 250000 :total-km 30000 :business-km 12000}))))
    (testing "never more than the allowance"
      (is (about= 60000 (ded {:allowance 60000 :logbook? true :vehicle-value 250000 :total-km 30000 :business-km 12000}))))
    (testing "the band's top value belongs to that band; above R800,000 is the last band"
      ;; R100,000 car, 20,000 km all business: 33,940 + 20,000 x 1.941 = 72,760
      (is (about= 72760 (ded {:allowance 100000 :logbook? true :vehicle-value 100000 :total-km 20000 :business-km 20000})))
      ;; R900,000 car: 211,121 + 20,000 x 3.654 = 284,201
      (is (about= 284201 (ded {:allowance 300000 :logbook? true :vehicle-value 900000 :total-km 20000 :business-km 20000}))))
    (testing "business km can't be more than the total"
      (is (about= 72760 (ded {:allowance 100000 :logbook? true :vehicle-value 100000 :total-km 20000 :business-km 25000}))))))

(deftest interest-exemption
  (let [cfg (c/get-tax-returns-config)]
    (is (= 6200 (tax/taxable-interest 30000 40 cfg)))
    (is (= 0 (tax/taxable-interest 30000 70 cfg)))
    (is (= 0 (tax/taxable-interest 10000 40 cfg)))))
