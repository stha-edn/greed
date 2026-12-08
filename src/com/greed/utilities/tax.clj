(ns com.greed.utilities.tax
  (:require [com.core :as c]))

(def ^:private default-age-secondary-rebate 65)
(def ^:private default-age-tertiary-rebate 75)

;; Medical aid credit and the retirement deduction come from the tax config,
;; so each year's values live with that year's brackets (tax.edn for now,
;; tax_returns.edn for the returns simulator's year).

(defn medical-tax-credit
  "Annual medical scheme fees tax credit: :main a month for the member and
   the first dependant, :additional for each further dependant."
  ([dependants] (medical-tax-credit dependants (c/get-tax-config)))
  ([dependants config]
   (let [{:keys [main additional] :or {main 376 additional 254}} (:medical-credit config)
         main-and-first (min (inc dependants) 2)
         extra (max 0 (dec dependants))]
     (* 12 (+ (* main-and-first main)
              (* extra additional))))))

(defn ra-deduction
  "Retirement deduction (pension, provident and RA together): contributions
   up to :rate of income, at most :cap a year."
  ([annual-income contributions] (ra-deduction annual-income contributions (c/get-tax-config)))
  ([annual-income contributions config]
   (let [{:keys [rate cap] :or {rate 0.275 cap 430000}} (:retirement-deduction config)]
     (min contributions (* rate annual-income) cap))))

(defn uif
  "The employee's monthly UIF: :rate of the salary, up to :monthly-ceiling."
  ([monthly-salary] (uif monthly-salary (c/get-tax-config)))
  ([monthly-salary config]
   (let [{:keys [rate monthly-ceiling] :or {rate 0.01 monthly-ceiling 17712}} (:uif config)]
     (* rate (min (max 0 monthly-salary) monthly-ceiling)))))

(defn additional-medical-credit
  "Section 6B additional medical expenses tax credit, a year (SARS):
     65 or older, or a disability in the family:
       33.3% of medical aid fees above 3x the medical tax credit,
       plus 33.3% of out-of-pocket medical expenses.
     Everyone else:
       25% of (medical aid fees above 4x the medical tax credit, plus
       out-of-pocket expenses), only for the part above 7.5% of taxable
       income.
   `mtc` is the year's medical scheme fees tax credit; `taxable-income` is
   before this credit."
  [{:keys [age medical-monthly out-of-pocket mtc taxable-income disability?]}]
  (let [fees     (* 12 (or medical-monthly 0))
        oop      (or out-of-pocket 0)
        mtc      (or mtc 0)]
    (if (or disability? (>= (or age 0) 65))
      (+ (* 0.333 (max 0 (- fees (* 3 mtc))))
         (* 0.333 oop))
      (* 0.25 (max 0 (- (+ (max 0 (- fees (* 4 mtc))) oop)
                        (* 0.075 (or taxable-income 0))))))))

(defn taxable-interest
  "Local interest above the year's tax-free amount (more from 65)."
  [interest age config]
  (let [{:keys [under-65 age-65-plus] :or {under-65 23800 age-65-plus 34500}} (:interest-exemption config)]
    (max 0 (- (or interest 0) (if (>= (or age 0) 65) age-65-plus under-65)))))

(defn travel-deduction
  "What a logbook lets you deduct from a travel allowance (SARS deemed
   cost): business kilometres times the rate per km for the vehicle's value,
   the fixed cost spread over all kilometres plus fuel and maintenance, at
   most the allowance. Nothing without a logbook. Assumes the car was used
   for the whole year and you paid its fuel and maintenance."
  [{:keys [allowance logbook? vehicle-value total-km business-km]} config]
  (let [allowance (or allowance 0)
        total     (or total-km 0)
        business  (min (or business-km 0) total)]
    (if (and logbook? (pos? allowance) (pos? total) (pos? business) (pos? (or vehicle-value 0)))
      (let [{:keys [fixed fuel maintenance]}
            (first (filter #(or (nil? (:up-to %)) (<= vehicle-value (:up-to %))) (get-in config [:travel :bands])))
            per-km (+ (/ fixed (double total)) (/ (+ fuel maintenance) 100.0))]
        (min allowance (* business per-km)))
      0)))

(defn calculate-income-tax
  "Calculates South African income tax for individuals based on SARS tax rates.

   Parameters:
   - annual-income: Annual taxable income in Rand
   - age: Age of the taxpayer in years
   - config: (optional) tax config map — defaults to config/tax.edn

   Returns a map with tax calculation details"
  ([annual-income age] (calculate-income-tax annual-income age (c/get-tax-config)))
  ([annual-income age config]

   (when (or (not (number? annual-income)) (neg? annual-income))
     (throw (IllegalArgumentException. "Annual income must be a positive number")))

   (when (or (not (number? age)) (neg? age))
     (throw (IllegalArgumentException. "Age must be a positive number")))

   (let [tax config
         rebates-config (or (:rebates tax) {})
         thresholds-config (or (:thresholds tax) {})
         age-bands-config (or (:age-bands tax) {})
         age-tertiary (get age-bands-config :tertiary-rebate-from default-age-tertiary-rebate)
         age-secondary (get age-bands-config :secondary-rebate-from default-age-secondary-rebate)
         primary (get rebates-config :primary 0)
         secondary (get rebates-config :secondary 0)
         tertiary (get rebates-config :tertiary 0)
         tax-threshold (cond
                         (>= age age-tertiary) (get thresholds-config :age-75-plus 0)
                         (>= age age-secondary) (get thresholds-config :age-65-plus 0)
                         :else (get thresholds-config :under-65 0))
        ;; Determine which tax bracket applies (from config)
         brackets (or (:tax-brackets tax) [])
         bracket-index (->> brackets
                            (keep-indexed (fn [i b] (when (<= (get b :threshold 0) (or annual-income 0)) i)))
                            last)
         applicable-bracket (when bracket-index (nth brackets bracket-index))
         next-bracket (when (and bracket-index (< (inc bracket-index) (count brackets)))
                        (nth brackets (inc bracket-index)))
        ;; Calculate gross tax (guard when no bracket or missing config)
         excess (if applicable-bracket
                  (- (or annual-income 0) (get applicable-bracket :threshold 0))
                  0)
         gross-tax (if applicable-bracket
                     (+ (get applicable-bracket :base-tax 0)
                        (* excess (get applicable-bracket :rate 0)))
                     0)
        ;; Apply rebates based on age (from config age-bands)
         rebates (cond
                   (>= age age-tertiary) (+ primary secondary tertiary)
                   (>= age age-secondary) (+ primary secondary)
                   :else primary)

        ;; Final tax calculation
         net-tax (max 0 (- gross-tax (or rebates 0)))]

    ;; Return detailed tax calculation
     {:annual-income annual-income
      :age age
      :tax-threshold tax-threshold
      :gross-tax gross-tax
      :rebates rebates
      :net-tax net-tax
      :net-income (- annual-income net-tax)
      :effective-rate (if (pos? annual-income)
                        (* 100 (/ net-tax annual-income))
                        0)
     ;; Bracket context for the UI breakdown
      :brackets brackets
      :bracket-index bracket-index
      :bracket-threshold (when applicable-bracket (get applicable-bracket :threshold 0))
      :marginal-rate (if applicable-bracket (* 100 (get applicable-bracket :rate 0)) 0)
      :next-threshold (when next-bracket (get next-bracket :threshold 0))
      :income-to-next-bracket (when next-bracket
                                (max 0 (- (get next-bracket :threshold 0) (or annual-income 0))))})))

(comment

  (calculate-income-tax 600000 28))
