(ns com.greed.payslips.payspace
  "Reads a PaySpace payslip from its text (com.greed.statements.pdf).

   A PaySpace payslip has sections, each a header line then item lines:
     Income        Basic Pay [qty] 40,000.00 3601 320,000.00 ... Total Earnings
     Deductions    Tax Paid 7,839.75 4102 62,718.00 ... Total Deductions
     Net Pay       Net Pay 31,983.13
     Package Structure Breakdown / Company Contributions   (ignored)
     Fringe Benefits / Personal   Group Cover Fringe Benefit 500.00 3801 ...
   Most item lines carry a SARS IRP5 source code, which says what the line
   is whatever the employer calls it: 4102 PAYE, 4141 UIF, 4001 pension,
   4003 provident fund, 4005 medical aid, 4006 retirement annuity, 38xx
   taxable benefits. The right-hand column (company contributions, leave)
   can share a line with the left one, so only the first item on a line is
   read, and fringe lines only count with a 38xx code."
  (:require [clojure.string :as str]))

(def ^:private money #"^-?\d{1,3}(?:,\d{3})*\.\d{2}$")
(def ^:private code #"^[34]\d{3}$")

(defn- ->amount [s] (Double/parseDouble (str/replace s "," "")))

(defn- item
  "One item line: {:label :current :code}, or nil when the line has no
   amount. The current amount is the one just before the SARS code. With no
   code: of three amounts (balance, current, YTD) the middle one; of two, the
   first in Deductions (current, YTD) and the last elsewhere (a total's
   quantity, current); of one, that one."
  [line section]
  (let [tokens (str/split (str/trim line) #"\s+")
        [label-tokens rest-tokens] (split-with #(not (or (re-matches money %) (re-matches code %))) tokens)
        label (str/join " " label-tokens)]
    (when (and (seq label) (seq rest-tokens))
      ;; stop at the first word: anything after it is the right-hand column
      (let [nums (vec (take-while #(or (re-matches money %) (re-matches code %)) rest-tokens))
            ci   (first (keep-indexed (fn [i t] (when (re-matches code t) i)) nums))
            amts (filterv #(re-matches money %) nums)]
        (cond
          (and ci (pos? ci) (re-matches money (nums (dec ci))))
          {:label label :current (->amount (nums (dec ci))) :code (nums ci)}

          (seq amts)
          {:label label
           :current (->amount (cond
                                (> (count amts) 2)        (amts (- (count amts) 2))
                                (= :deductions section)   (first amts)
                                :else                     (peek amts)))})))))

(defn- section-of
  "The section a header line starts. Headers carry the column titles (\"...
   Current ... YTD Amount\"), so an item named like a section (\"Income
   Protection\") is not taken for one."
  [line]
  (let [header? #(and (str/starts-with? line %) (str/includes? line "YTD"))]
    (cond
      (header? "Income ")                     :income
      (header? "Deductions ")                 :deductions
      (header? "Fringe Benefits")             :fringe
      (str/starts-with? line "Package Structure") :package
      (re-find #"^Net Pay\b" line)            :net)))

(defn payspace?
  "True when the text reads like a PaySpace payslip: its totals, and the
   Tax Code column with SARS source codes. Other payroll systems print
   \"Total Earnings\" and \"Net Pay\" too."
  [text]
  (and (every? #(str/includes? text %) ["Total Earnings" "Total Deductions" "Net Pay" "Tax Code"])
       (boolean (re-find #"\b3[67]\d\d\b" text))))

(def ^:private deduction-codes
  {"4102" :paye "4141" :uif "4001" :pension "4003" :pension "4005" :medical "4006" :ra})

(defn read-text
  "The payslip in the text, in rands a month:
     {:gross :paye :uif :pension :medical :ra :fringe :others :net-pay :run}
   :others are deductions without a known code, as [{:name :amount}].
   Returns {:error :not-a-payslip} when it isn't a PaySpace payslip."
  [text]
  (if-not (payspace? text)
    {:error :not-a-payslip}
    (let [lines (str/split-lines text)
          items (loop [[l & more] lines, sec nil, acc []]
                  (if (nil? l)
                    acc
                    (let [l (str/trim l)]
                      (if-let [s (section-of l)]
                        (recur more s (if (= :net s)
                                        (conj acc (assoc (item l :net) :section :net))
                                        acc))
                        (recur more sec (if-let [it (and sec (item l sec))]
                                          (conj acc (assoc it :section sec))
                                          acc))))))
          in    (fn [sec] (filter #(= sec (:section %)) items))
          total? #(str/starts-with? (:label %) "Total")
          sum   (fn [xs] (reduce + 0.0 (map :current xs)))
          income (in :income)
          deductions (remove total? (in :deductions))
          by-kind (group-by #(get deduction-codes (:code %) :other) deductions)
          earnings-total (some #(when (= "Total Earnings" (:label %)) (:current %)) income)]
      {:gross   (or earnings-total (sum (remove total? income)))
       :paye    (sum (:paye by-kind))
       :uif     (sum (:uif by-kind))
       :pension (sum (:pension by-kind))
       :medical (sum (:medical by-kind))
       :ra      (sum (:ra by-kind))
       :others  (vec (for [{:keys [label current]} (:other by-kind)
                           :when (pos? current)]
                       {:name label :amount current}))
       :fringe  (sum (filter #(some-> (:code %) (str/starts-with? "38")) (remove total? (in :fringe))))
       :net-pay (some :current (in :net))
       :run     (some->> (re-find #"Run:\s*([A-Z][a-z]+ - \d{4})" text) second)})))
