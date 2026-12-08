(ns com.greed.payslips.core
  "Reading an uploaded payslip PDF, in memory: the file is never stored.
   PaySpace payslips by their layout (com.greed.payslips.payspace); any
   other payslip by its wording (com.greed.payslips.generic)."
  (:require [com.greed.payslips.generic :as generic]
            [com.greed.payslips.payspace :as payspace]
            [com.greed.statements.pdf :as pdf]))

(defn read-text
  "The payslip in the text: the PaySpace reader for a PaySpace payslip,
   otherwise the general one. Both give payspace/read-text's shape."
  [text]
  (let [p (when (payspace/payspace? text) (payspace/read-text text))]
    (if (and (:gross p) (:net-pay p))
      p
      (generic/read-text text))))

(defn read-payslip-pdf
  "The payslip in the PDF's bytes (see read-text), or {:error kw}:
   pdf/pdf->text's errors, or :not-a-payslip."
  [^bytes bs]
  (let [{:keys [text error]} (pdf/pdf->text bs)]
    (if error
      {:error error}
      (read-text text))))

(defn- whole [x] (int (Math/round (double (or x 0)))))

(defn ->form
  "A read payslip as salary-form values (data/read-payslip-form's shape),
   over `current` (the person's saved values, for what a payslip doesn't
   show: payday and medical aid dependants). Net Pay becomes the take-home
   pay; an RA on the payslip becomes its yearly amount. Medical aid or an RA
   not on the payslip is paid personally. :payslip keeps what was read."
  [{:keys [gross pension medical ra fringe others net-pay paye uif run]} current]
  (merge current
         {:salary               (whole gross)
          :pension              (whole pension)
          :fringe               (whole fringe)
          :medical              (whole medical)
          :medical-from-salary? (pos? (whole medical))
          :ra-annual            (whole (* 12 (or ra 0)))
          :ra-from-salary?      (pos? (whole ra))
          :others               (vec (for [{:keys [name amount]} others
                                           :when (pos? (whole amount))]
                                       {:name name :amount (whole amount)}))
          :take-home            (when (pos? (whole net-pay)) (whole net-pay))}
         ;; not on the payslip: paid personally, keeping the saved amount
         (when-not (pos? (whole medical))
           {:medical (or (:medical current) 0) :medical-from-salary? false})
         (when-not (pos? (whole ra))
           {:ra-annual (or (:ra-annual current) 0) :ra-from-salary? false})
         {:payslip {:run       run
                    :salary    (whole gross)
                    :pension   (whole pension)
                    :fringe    (whole fringe)
                    :medical   (whole medical)
                    :ra-annual (whole (* 12 (or ra 0)))
                    :others    (vec (for [{:keys [name amount]} others
                                          :when (pos? (whole amount))]
                                      {:name name :amount (whole amount)}))
                    :take-home (when (pos? (whole net-pay)) (whole net-pay))
                    :paye      paye
                    :uif       uif}}))
