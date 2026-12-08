(ns com.greed.payslips.generic
  "Reads a payslip from any payroll system, from its text
   (com.greed.statements.pdf), when it isn't a layout greed knows
   (com.greed.payslips.payspace).

   It finds lines by their wording, not their position: the totals (gross
   pay, total deductions, net pay) and the deductions SARS cares about
   (PAYE, UIF, pension or provident fund, medical aid, an RA). A line can
   carry several amounts (hours, rate, this month, year to date) and two
   columns can share a line, so the reader keeps every amount it finds and
   picks the ones that add up: gross pay minus deductions is net pay.
   Employer contributions and year-to-date lines are left out. Anything
   else deducted becomes one \"Other deductions\" line, which the person can
   rename or split on the form."
  (:require [clojure.string :as str]))

(def ^:private months
  "January|February|March|April|May|June|July|August|September|October|November|December")

(def ^:private money
  "An amount with cents: 1,234.56, 1234,56 (decimal comma), R1,234.56,
   -1,234.56 or (1,234.56)."
  #"^\(?-?R?(?:\d+(?:,\d{3})*\.\d{2}|\d+,\d{2})\)?$")

(defn- join-thousands
  "\"30 000.00\" -> \"30000.00\": South African payslips often group
   thousands with a space."
  [line]
  (str/replace line #"(?<![\d.,])(\d{1,3}(?:[  ]\d{3})+)([.,]\d{2})(?!\d)"
               (fn [[_ whole cents]] (str (str/replace whole #"[  ]" "") cents))))

(defn- ->amount [token]
  (let [t (str/replace token #"[()R\-]" "")
        t (if (re-matches #"\d+,\d{2}" t) (str/replace t "," ".") (str/replace t "," ""))]
    (Double/parseDouble t)))

(defn segments
  "A line as [label amounts] pairs: each run of words with the amounts
   after it. Two columns on one line give two pairs. Labels are lower case."
  [line]
  (loop [[t & more] (str/split (str/trim (join-thousands line)) #"\s+")
         label [] nums [] out []]
    (cond
      (nil? t)
      (cond-> out (and (seq label) (seq nums)) (conj [(str/lower-case (str/join " " label)) nums]))

      (re-matches money t)
      (recur more label (conj nums (->amount t)) out)

      (seq nums)
      (recur more [t] [] (cond-> out (seq label) (conj [(str/lower-case (str/join " " label)) nums])))

      :else
      (recur more (conj label t) nums out))))

(def ^:private not-the-employees
  "Employer contributions, year-to-date and tax-working lines."
  #"employer|company|\(er\)|\ber\b|ytd|year to date|taxable|tax code|annual|rate|hours|leave|b/f")

(def ^:private fields
  "First match wins, so the totals come before the items they total."
  [[:net        #"\bnett? (pay|salary|amount|income)\b|take[- ]home|amount paid|net to bank"]
   [:gross      #"total earnings|gross (pay|earnings|salary|remuneration|income)|total gross|total income"]
   [:deductions #"total deductions"]
   [:fringe     #"total (fringe|taxable) benefits?"]
   [:ra         #"retirement annuity|\bra\b"]
   [:pension    #"pension|provident|retirement fund|\bgepf\b"]
   [:medical    #"medical|med aid|health"]
   [:uif        #"\buif\b|unemployment"]
   [:paye       #"\bpaye\b|\bsite\b|income tax|^tax\b|tax paid|\btax$"]])

(def ^:private totals #{:net :gross :deductions :fringe})

(defn- field-of
  "The field the label names, or nil. The first match decides: an
   employer's or year-to-date line is then left out, not tried as another
   field."
  [label]
  (when-let [k (some (fn [[k re]] (when (re-find re label) k)) fields)]
    (when (or (totals k) (not (re-find not-the-employees label)))
      k)))

(defn- candidates
  "{field [amounts in reading order]} for every line the reader recognises."
  [text]
  (reduce (fn [acc [label nums]]
            (if-let [k (field-of label)]
              (update acc k (fnil into []) (filter pos? nums))
              acc))
          {}
          (mapcat segments (str/split-lines text))))

(defn- close? [a b] (< (Math/abs (- (double a) (double b))) 0.02))

(defn- gross-and-net
  "The gross and net pay that belong together: net is less than gross but
   not by more than 70%, and when the payslip prints its total deductions,
   gross minus that total is net. The smallest such gross is this month's
   (year-to-date totals are larger)."
  [{:keys [gross net deductions]}]
  (let [pairs (for [g (sort (distinct gross))
                    n (sort > (distinct net))
                    :when (and (< n g) (>= n (* 0.3 g)))
                    :let [d (first (filter #(close? (- g %) n) deductions))]]
                {:gross g :net n :deductions d
                 :rank (if (or d (empty? deductions)) 0 1)})]
    (first (sort-by (juxt :rank :gross (comp - :net)) pairs))))

(def ^:private deduction-keys [:paye :uif :pension :medical :ra])

(defn- choices
  "Every way of picking one amount per deduction, as [[index amount] ...];
   a deduction not on the payslip is 0."
  [options]
  (reduce (fn [acc opts] (for [picked acc, o (map-indexed vector opts)] (conj picked o)))
          [[]]
          options))

(defn- pick-deductions
  "One amount per deduction, together no more than the room (total
   deductions, or gross minus net). Prefers each line's first amount, which
   is this month's on most layouts. UIF is never more than R177.12."
  [cands room]
  (let [options (for [k deduction-keys]
                  (let [vs (vec (take 4 (distinct (get cands k))))]
                    (if (seq vs) vs [0.0])))
        fits    (for [picked (choices options)
                      :let [amounts (map second picked)]
                      :when (and (<= (reduce + amounts) (+ room 0.01))
                                 (<= (nth amounts 1) 177.13))]
                  picked)
        best    (first (sort-by #(reduce + (map first %)) fits))]
    (zipmap deduction-keys (if best (map second best) (repeat 0.0)))))

(defn read-text
  "The payslip in the text, in rands a month, in payspace/read-text's shape:
     {:gross :paye :uif :pension :medical :ra :fringe :others :net-pay :run}
   or {:error :not-a-payslip} when no gross and net pay that fit are found."
  [text]
  (let [cands (candidates text)]
    (if-let [{:keys [gross net deductions]} (gross-and-net cands)]
      (let [room   (or deductions (- gross net))
            picked (pick-deductions cands room)
            other  (- room (reduce + (vals picked)))
            run    (re-find (re-pattern (str "\\b(" months ")\\b[\\s\\-/]*(20\\d\\d)")) text)]
        (merge picked
               {:gross   gross
                :net-pay net
                :fringe  (or (first (:fringe cands)) 0.0)
                :others  (if (>= other 0.5)
                           [{:name "Other deductions" :amount (/ (Math/round (* 100.0 other)) 100.0)}]
                           [])
                :run     (when run (str (nth run 1) " " (nth run 2)))}))
      {:error :not-a-payslip})))
