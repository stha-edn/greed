(ns com.greed.ui.app.salary
  "Salary and deductions, on Budget (Tax links to it, see tax-link).

   Payslip first: upload a PaySpace payslip and the form is laid out around
   it. What the payslip showed is marked \"From payslip\", stays editable,
   and shows \"Edited · payslip said R...\" with an Undo once changed; below
   it, only what a payslip can't show (payday, dependants, medical aid or an
   RA paid personally). Whether medical aid and the RA come off the salary
   follows from where they are. What was read is kept (never the file), so
   the form looks the same next time.

   Without a payslip: the same figures, filled in by hand.

   Either way PAYE and UIF are worked out as you type, and the budget uses
   the take-home pay."
  (:require [clojure.string :as str]
            [com.biffweb :as biff]
            [com.greed.data.core :as data]
            [com.greed.payslips.core :as payslips]
            [com.greed.utilities.payslip :as payslip]
            [com.greed.ui :as ui]
            [com.greed.ui.components.headers :as headers]
            [com.greed.ui.components.hero :as hero]
            [com.greed.ui.components.shared :as shared]
            [com.greed.ui.components.svgs :as svgs]))

(defn- rands
  "R1,234.56, or R1,234 when there are no cents."
  [x]
  (let [x (double (or x 0))]
    (if (== x (Math/rint x))
      (format "R%,d" (long x))
      (format "R%,.2f" x))))

(defn- ordinal [d]
  (str d (if (<= 11 (mod d 100) 13)
           "th"
           (case (mod d 10) 1 "st" 2 "nd" 3 "rd" "th"))))

(defn- next-path
  "Where to go after saving: the Payslip page."
  [_]
  "/app/payslip")

;; ---------------------------------------------------------------------------
;; The payslip: what comes off, and what's left

(defn- line [label value & {:keys [hint minus? strong?]}]
  [:div {:class (str "flex items-baseline justify-between gap-4 py-1.5 "
                     (if strong? "text-zinc-900" "text-zinc-600"))}
   [:span {:class (str "min-w-0 text-sm " (when strong? "font-semibold"))}
    label
    (when hint [:span {:class "ml-1.5 text-xs text-zinc-400"} hint])]
   [:span {:class (str "flex-shrink-0 text-sm tabular-nums " (if strong? "font-semibold" "text-zinc-900"))}
    (if minus? (str "−" (rands value)) (rands value))]])

(defn breakdown
  "The payslip for these inputs, and the take-home pay greed will use."
  [p take-home-override]
  (let [{:keys [gross fringe paye uif pension medical ra others take-home]} (payslip/estimate p)
        used (payslip/take-home take-home-override p)]
    [:div {:class "rounded-lg bg-zinc-50 px-4 py-3 ring-1 ring-zinc-200/70"}
     [:p {:class "text-xs font-semibold uppercase tracking-[0.06em] text-zinc-500"} "Your payslip, estimated"]
     [:div {:class "mt-2 divide-y divide-zinc-200/70"}
      [:div
       (line "Gross salary" gross)
       (when (pos? fringe)
         [:p {:class "pb-1 text-xs text-zinc-500"}
          "Plus " (rands fringe) " of taxable benefits, taxed but not paid to you."])]
      [:div
       (line "PAYE (income tax)" paye :minus? true)
       (line "UIF" uif :minus? true :hint "1%, at most R177.12")
       (when (pos? pension) (line "Pension or provident fund" pension :minus? true))
       (when (pos? medical) (line "Medical aid" medical :minus? true))
       (when (pos? ra) (line "Retirement annuity" ra :minus? true))
       (for [{:keys [name amount]} others]
         (line name amount :minus? true))]
      [:div
       (line "Take-home pay" take-home :strong? true :hint "estimate")]]
     (when (and take-home-override (pos? take-home-override))
       (let [diff (- take-home-override take-home)]
         [:p {:class "mt-2 border-t border-zinc-200/70 pt-2 text-xs leading-relaxed text-zinc-600"}
          "Your budget uses your payslip amount, "
          [:span {:class "font-semibold tabular-nums text-zinc-900"} (rands used)] ". "
          (when (>= (Math/abs (double diff)) 1)
            (str "That's " (rands (Math/abs (double diff))) (if (pos? diff) " more" " less")
                 " than the estimate"
                 (when (neg? diff) ": a deduction may be missing above")
                 "."))]))]))

(defn estimate
  "POST /app/salary/estimate: the breakdown for the form as it is now."
  [{:keys [session params] :as ctx}]
  (let [form (data/read-payslip-form params)
        age  (:user/age (data/get-user ctx (:uid session)))]
    (breakdown (data/form->payslip form age) (:take-home form))))

;; ---------------------------------------------------------------------------
;; The form

(defn- money-input [id label value & {:keys [hint]}]
  [:div
   (shared/form-label id label)
   [:div {:class "relative flex items-center"}
    [:div {:class "pointer-events-none absolute left-3 select-none text-sm font-medium text-zinc-500"} "R"]
    [:input {:class (str (shared/base-input-class) " pl-7")
             :id id :name id :type "number" :min "0" :step "0.01" :inputmode "decimal"
             :value (when (and value (pos? value)) (str value))
             :placeholder "0"}]]
   (when hint [:p {:class "mt-1 text-xs text-zinc-500"} hint])])

(defn- from-salary-box [id label checked?]
  [:label {:class "mt-3 flex cursor-pointer items-start gap-2.5 text-sm text-zinc-700" :for id}
   [:input {:type "checkbox" :id id :name id :checked checked?
            :class "mt-0.5 h-4 w-4 rounded border-zinc-300 text-brand-600 focus:ring-brand-500"}]
   [:span label]])

(defn- group [title blurb & body]
  [:div {:class "border-t border-zinc-100 pt-5"}
   [:p {:class "text-sm font-semibold tracking-tight text-zinc-900"} title]
   (when blurb [:p {:class "mt-0.5 text-xs leading-relaxed text-zinc-500"} blurb])
   (into [:div {:class "mt-4"}] body)])

;; ---------------------------------------------------------------------------
;; Fields read from a payslip: a badge says so, and turns into "Edited" (with
;; the payslip's figure and an Undo) when the person changes the amount.

(def ^:private mark-js
  "var w=this.closest('[data-slip]');if(w){var e=Math.abs(parseFloat(w.dataset.slip||0)-parseFloat(this.value||0))>=0.005;w.querySelector('[data-from]').hidden=e;w.querySelector('[data-edited]').hidden=!e}")

(def ^:private undo-js
  "var w=this.closest('[data-slip]'),i=w.querySelector('input[data-amount]');i.value=w.dataset.slip;i.dispatchEvent(new Event('input',{bubbles:true}))")

(defn- edited? [value detected]
  (>= (Math/abs (- (double (or value 0)) (double (or detected 0)))) 0.005))

(defn- badges [value detected]
  (let [e? (edited? value detected)]
    (list
     [:span {:data-from "" :hidden e?
             :class "[&[hidden]]:hidden inline-flex items-center rounded-full bg-brand-50 px-2 py-0.5 text-[11px] font-medium text-brand-700 ring-1 ring-brand-600/15"}
      "From payslip"]
     [:span {:data-edited "" :hidden (not e?)
             :class "[&[hidden]]:hidden inline-flex items-center gap-1.5 rounded-full bg-amber-50 px-2 py-0.5 text-[11px] font-medium text-amber-800 ring-1 ring-amber-600/20"}
      (str "Edited · payslip said " (rands detected))
      [:button {:type "button" :onclick undo-js :class "font-semibold underline underline-offset-2 hover:text-amber-900"} "Undo"]])))

(defn- slip-field
  "A money field filled from the payslip."
  [id label value detected & {:keys [hint]}]
  [:div {:data-slip (str (or detected 0))}
   [:div {:class "mb-1 flex flex-wrap items-center justify-between gap-x-2 gap-y-1"}
    [:label {:class "text-sm font-medium text-zinc-700" :for id} label]
    [:span {:class "flex items-center"} (badges value detected)]]
   [:div {:class "relative flex items-center"}
    [:div {:class "pointer-events-none absolute left-3 select-none text-sm font-medium text-zinc-500"} "R"]
    [:input {:class (str (shared/base-input-class) " pl-7")
             :id id :name id :type "number" :min "0" :step "0.01" :inputmode "decimal"
             :data-amount "" :oninput mark-js
             :value (when (and value (pos? value)) (str value)) :placeholder "0"}]]
   (when hint [:p {:class "mt-1 text-xs text-zinc-500"} hint])])

(def ^:private remove-row-js
  "var f=this.form;this.closest('.other-row').remove();f.dispatchEvent(new Event('change',{bubbles:true}))")

(defn- other-row
  "An other-deduction row. With `detected` (its amount on the payslip) it
   carries the payslip badges; with :added? it says the person added it."
  [{:keys [name amount]} & {:keys [detected added?]}]
  (let [slip? (some? detected)]
    [:div (cond-> {:class "other-row"} slip? (assoc :data-slip (str detected)))
     (when (or slip? added?)
       [:div {:class "mb-1 flex items-center gap-2"}
        (if slip?
          (badges amount detected)
          [:span {:class "inline-flex items-center rounded-full bg-zinc-100 px-2 py-0.5 text-[11px] font-medium text-zinc-600 ring-1 ring-zinc-200"}
           "Added by you"])])
     [:div {:class "flex items-center gap-2"}
      [:input {:class (shared/base-input-class) :name "other-name" :type "text" :maxlength "60"
               :value name :placeholder "e.g. Union fees" :aria-label "Deduction name"}]
      [:div {:class "relative flex w-36 flex-shrink-0 items-center"}
       [:div {:class "pointer-events-none absolute left-3 select-none text-sm font-medium text-zinc-500"} "R"]
       [:input (cond-> {:class (str (shared/base-input-class) " pl-7")
                        :name "other-amount" :type "number" :min "0" :step "0.01" :inputmode "decimal"
                        :value (when (and amount (pos? amount)) (str amount)) :placeholder "0"
                        :aria-label "Amount a month"}
                 slip? (assoc :data-amount "" :oninput mark-js))]]
      [:button {:type "button" :title "Remove" :aria-label "Remove this deduction" :onclick remove-row-js
                :class "flex h-9 w-9 flex-shrink-0 items-center justify-center rounded-md text-zinc-400 hover:bg-zinc-100 hover:text-zinc-700"}
       (svgs/close {:class "h-4 w-4"})]]]))

(defn- add-row-button [template-id label]
  [:button {:type "button"
            :onclick (str "var t=document.getElementById('" template-id "');document.getElementById('other-rows').insertAdjacentHTML('beforeend',t.innerHTML)")
            :class "mt-2 text-sm font-medium text-brand-700 hover:text-brand-800"}
   label])

(defn- slip-hidden
  "What was read from the payslip, sent back with the form so it's kept."
  [{:keys [run salary pension fringe medical ra-annual others take-home paye uif]}]
  (list
   (for [[k v] [["slip-run" run] ["slip-salary" salary] ["slip-pension" pension] ["slip-fringe" fringe]
                ["slip-medical" medical] ["slip-ra-annual" ra-annual] ["slip-take-home" take-home]
                ["slip-paye" paye] ["slip-uif" uif]]
         :when (some? v)]
     [:input {:type "hidden" :name k :value (str v)}])
   (for [{:keys [name amount]} others]
     (list [:input {:type "hidden" :name "slip-other-name" :value name}]
           [:input {:type "hidden" :name "slip-other-amount" :value (str amount)}]))))

;; ---------------------------------------------------------------------------
;; The form

(defn stored-values
  "The person's saved salary and deductions, in data/read-payslip-form's
   shape."
  [ctx uid]
  (let [f  (data/get-finances ctx uid)
        tp (data/get-tax-profile ctx uid)]
    {:salary               (:finances/salary f)
     :payday               (:finances/payday f)
     :pension              (or (:finances/pension-monthly f) 0)
     :fringe               (or (:finances/fringe-monthly f) 0)
     :medical              (or (:tax-profile/medical-monthly tp) 0)
     :dependants           (or (:tax-profile/medical-dependants tp) 0)
     ;; most people with medical aid pay it through payroll
     :medical-from-salary? (if tp (boolean (:tax-profile/medical-from-salary? tp)) true)
     :ra-annual            (or (:tax-profile/ra-annual tp) 0)
     :ra-from-salary?      (boolean (:tax-profile/ra-from-salary? tp))
     :others               (or (:finances/other-deductions f) [])
     :take-home            (:finances/take-home f)
     :payslip              (:finances/payslip f)}))

(def ^:private upload-errors
  {:no-file "Choose your payslip PDF first."
   :too-large "That file is too big for a payslip. Download the payslip PDF from PaySpace again."
   :not-pdf "That isn't a PDF. Download your payslip from PaySpace as a PDF."
   :too-many-pages "That PDF has too many pages for one payslip."
   :password-protected "That payslip is password-protected. Open it, save a copy without the password, then upload that."
   :no-text "That PDF has no text in it, so it may be a scan or a photo. Download the payslip from PaySpace instead."
   :unreadable "That PDF could not be read. Try downloading it again."
   :not-a-payslip "greed can read PaySpace payslips for now. You can still fill this in yourself."})

(defn- upload-input
  "The file picker: choosing a file uploads it (the form around it posts on
   change). Read in memory, never kept."
  [label class]
  (biff/form
   {:action "/app/salary/upload" :enctype "multipart/form-data"
    :hx-post "/app/salary/upload" :hx-encoding "multipart/form-data"
    :hx-trigger "change" :hx-target "#salary-form" :hx-swap "outerHTML"
    :class "inline"}
   [:label {:class (str "cursor-pointer " class)}
    label
    [:input {:type "file" :name "payslip" :accept "application/pdf,.pdf" :class "sr-only"}]]))

(defn- error-note [error]
  [:p {:role "alert" :class "mt-3 rounded-md bg-rose-50 px-3 py-2 text-sm text-rose-700"}
   (get upload-errors error (upload-errors :unreadable))])

(defn- paye-check
  "How greed's PAYE compares with the payslip's."
  [slip v age]
  (when-let [theirs (:paye slip)]
    (let [ours (:paye (payslip/estimate (data/form->payslip v age)))
          off  (- theirs ours)]
      (if (< (Math/abs (double off)) 1)
        "greed's PAYE matches your payslip."
        (str "Your payslip's PAYE is " (rands (Math/abs (double off))) (if (pos? off) " more" " less")
             " than greed's estimate" (when (pos? off) ": a taxable benefit or extra pay may be missing") ".")))))

(defn- estimate-panel [v age & {:keys [take-home-field?]}]
  [:div {:class "border-t border-zinc-100 pt-5"}
   [:div {:id "payslip-estimate"
          :hx-post "/app/salary/estimate"
          :hx-trigger "input from:closest form delay:300ms, change from:closest form"
          :hx-include "closest form"
          :hx-swap "innerHTML"}
    (breakdown (data/form->payslip v age) (:take-home v))]
   (when take-home-field?
     [:div {:class "mt-4"}
      (money-input "take-home" "Take-home pay on your payslip" (:take-home v)
                   :hint "Optional. If you fill this in, your budget uses it instead of the estimate.")])])

(defn- payday-input [v]
  [:div
   (shared/form-label "payday" "Payday")
   [:input {:class (shared/base-input-class) :id "payday" :name "payday" :type "number"
            :min "1" :max "31" :required true :value (some-> (:payday v) str)}]
   [:p {:class "mt-1 text-xs text-zinc-500"} "Day of the month you're paid"]])

(defn- dependants-input [v]
  [:div
   (shared/form-label "medical-dependants" "Medical aid dependants")
   [:input {:class (shared/base-input-class) :id "medical-dependants" :name "medical-dependants"
            :type "number" :min "0" :max "20" :value (str (or (:dependants v) 0))}]
   [:p {:class "mt-1 text-xs text-zinc-500"} "Not counting you. For your medical tax credit."]])

(defn- payslip-form
  "Filled from a payslip: what it showed, then what it can't show."
  [v slip age just-read? error]
  (let [on-slip? (fn [k] (or (pos? (or (k slip) 0)) (pos? (or (k v) 0))))
        med-on-slip? (pos? (or (:medical slip) 0))
        ra-on-slip?  (pos? (or (:ra-annual slip) 0))
        detected (into {} (map (juxt :name :amount)) (:others slip))
        check (paye-check slip v age)]
    (list
     ;; where it came from
     [:div {:class "rounded-lg bg-brand-50/60 px-4 py-3 ring-1 ring-brand-600/10"}
      [:div {:class "flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between"}
       [:div {:class "min-w-0"}
        [:p {:class "text-sm font-semibold text-zinc-900"}
         (str "From your " (or (:run slip) "last") " payslip")]
        [:p {:class "text-xs text-zinc-600"}
         (if just-read? "Check the figures, change anything that's wrong, then press Save." "You can change any figure, or upload a newer payslip.")
         (when check (str " " check))]]
       [:div {:class "flex flex-shrink-0 items-center gap-3 text-sm"}
        (upload-input "Upload a newer one" "font-medium text-brand-700 hover:text-brand-800")
        [:button {:type "button" :hx-get "/app/salary/form?mode=manual" :hx-target "#salary-form" :hx-swap "outerHTML"
                  :class "text-zinc-500 hover:text-zinc-800"}
         "Enter it yourself"]]]
      (when error (error-note error))]
     (biff/form
      {:action "/app/salary/save" :class "mt-5 space-y-5"}
      (slip-hidden slip)
      (group "From your payslip"
             "Change a figure if it's wrong: it's marked as edited, and the payslip's figure stays one click away."
             [:div {:class "grid grid-cols-1 gap-4 sm:grid-cols-2"}
              (slip-field "salary" "Gross pay" (:salary v) (:salary slip) :hint "Total earnings this month")
              (slip-field "take-home" "Net pay" (:take-home v) (:take-home slip) :hint "What's paid into your account. Your budget uses this.")
              (when (on-slip? :pension)
                (slip-field "pension-monthly" "Pension or provident fund" (:pension v) (:pension slip)))
              (when med-on-slip?
                (list (slip-field "medical-monthly" "Medical aid" (:medical v) (:medical slip))
                      [:input {:type "hidden" :name "medical-from-salary" :value "on"}]))
              (when ra-on-slip?
                (list (slip-field "ra-annual" "Retirement annuity, a year" (:ra-annual v) (:ra-annual slip)
                                  :hint "12 times the monthly deduction")
                      [:input {:type "hidden" :name "ra-from-salary" :value "on"}]))
              (when (on-slip? :fringe)
                (slip-field "fringe-monthly" "Taxable benefits" (:fringe v) (:fringe slip)
                            :hint "Fringe benefits: taxed, but not paid to you"))]
             [:div {:class "mt-5"}
              [:p {:class "text-xs font-medium text-zinc-500"} "Other deductions"]
              [:div {:id "other-rows" :class "mt-2 space-y-3"}
               (for [{:keys [name] :as row} (:others v)]
                 (if (contains? detected name)
                   (other-row row :detected (detected name))
                   (other-row row :added? true)))]
              [:template {:id "other-row-template"} (other-row {} :added? true)]
              (add-row-button "other-row-template" "+ Add a deduction the payslip missed")])
      (group "Not on your payslip"
             "Payslips don't show these."
             [:div {:class "grid grid-cols-1 gap-4 sm:grid-cols-2"}
              (payday-input v)
              (dependants-input v)
              (when-not med-on-slip?
                (money-input "medical-monthly" "Medical aid you pay yourself" (:medical v)
                             :hint "A month, if you're on medical aid but it isn't on your payslip"))
              (when-not ra-on-slip?
                (money-input "ra-annual" "Retirement annuity you pay yourself" (:ra-annual v)
                             :hint "A year, by debit order"))])
      (estimate-panel v age)
      [:div {:class "flex justify-end border-t border-zinc-100 pt-5"}
       (shared/btn :variant :dark :type "submit" "Save")]))))

(defn- manual-form
  "No payslip: upload one, or fill everything in."
  [v age error]
  (let [others (:others v)]
    (list
     [:div {:class "rounded-lg border-2 border-dashed border-zinc-300 bg-zinc-50/60 px-5 py-6 text-center"}
      [:p {:class "text-sm font-semibold text-zinc-900"} "Start with your payslip"]
      [:p {:class "mx-auto mt-1 max-w-[42ch] text-xs leading-relaxed text-zinc-500"}
       "Upload your PaySpace payslip (PDF) and greed fills this in. The file is read, never kept."]
      [:div {:class "mt-4"}
       (upload-input "Upload payslip" "inline-flex rounded-md bg-zinc-900 px-4 py-2 text-sm font-medium text-white hover:bg-zinc-800")]
      (when error (error-note error))]
     [:p {:class "mt-5 text-center text-xs font-medium uppercase tracking-[0.06em] text-zinc-400"} "Or fill it in yourself"]
     (biff/form
      {:action "/app/salary/save" :class "mt-3 space-y-5"}
      [:div {:class "grid grid-cols-1 gap-4 sm:grid-cols-2"}
       [:div
        (shared/form-label "salary" "Gross salary, a month")
        [:div {:class "relative flex items-center"}
         [:div {:class "pointer-events-none absolute left-3 select-none text-sm font-medium text-zinc-500"} "R"]
         [:input {:class (str (shared/base-input-class) " pl-7") :id "salary" :name "salary"
                  :type "number" :min "0" :step "0.01" :inputmode "decimal" :required true
                  :value (some-> (:salary v) str)}]]
        [:p {:class "mt-1 text-xs text-zinc-500"} "Everything you earn, before anything comes off"]]
       (payday-input v)]
      (group "Retirement"
             "Pension, provident fund and RA contributions lower your tax, up to 27.5% of your income (at most R430,000 a year)."
             [:div {:class "grid grid-cols-1 gap-4 sm:grid-cols-2"}
              (money-input "pension-monthly" "Pension or provident fund" (:pension v)
                           :hint "Your contribution, a month")
              [:div
               (money-input "ra-annual" "Retirement annuity" (:ra-annual v)
                            :hint "Your contributions, a year")
               (from-salary-box "ra-from-salary" "Deducted from my salary" (:ra-from-salary? v))]])
      (group "Medical aid"
             "You get a tax credit of R376 a month for you and your first dependant, and R254 for each one after that."
             [:div {:class "grid grid-cols-1 gap-4 sm:grid-cols-2"}
              (money-input "medical-monthly" "Medical aid" (:medical v) :hint "Your share, a month")
              (dependants-input v)]
             (from-salary-box "medical-from-salary" "Deducted from my salary" (:medical-from-salary? v)))
      (group "Other deductions"
             "Anything else on your payslip, like union fees, group life or a staff loan. These come off your take-home pay but don't change your tax."
             [:div {:id "other-rows" :class "space-y-2"}
              (map other-row (if (seq others) others [{}]))]
             [:template {:id "other-row-template"} (other-row {})]
             (add-row-button "other-row-template" "+ Add a deduction"))
      (group "Taxable benefits"
             "Benefits your employer pays for, like group cover or health insurance. They're on your payslip as fringe benefits: taxed as income, but not paid to you."
             [:div {:class "sm:w-1/2 sm:pr-2"}
              (money-input "fringe-monthly" "Taxable benefits" (:fringe v) :hint "The total, a month")])
      (estimate-panel v age :take-home-field? true)
      [:div {:class "flex justify-end border-t border-zinc-100 pt-5"}
       (shared/btn :variant :dark :type "submit" "Save")]))))

(defn form
  "The salary and deductions form, filled with `v` (stored-values' shape;
   the saved values when not given). With (:payslip v) it's laid out around
   the payslip; otherwise it asks for one, or for the figures. `upload` is
   the result of reading a payslip: {:read payslip} or {:error kw}."
  ([ctx] (form ctx nil nil))
  ([{:keys [session] :as ctx} v upload]
   (let [uid (:uid session)
         age (:user/age (data/get-user ctx uid))
         v   (or v (stored-values ctx uid))
         slip (:payslip v)]
     [:div {:id "salary-form" :class "bg-white p-6"}
      [:h2 {:class "text-base font-semibold tracking-tight text-zinc-900"} "Salary and deductions"]
      [:p {:class "mb-5 mt-0.5 text-xs leading-relaxed text-zinc-500"}
       "greed works out PAYE and UIF, and your budget uses your take-home pay."]
      (if slip
        (payslip-form v slip age (some? (:read upload)) (:error upload))
        (manual-form v age (:error upload)))])))

(defn form-get
  "GET /app/salary/form?mode=manual: the form without the payslip, to fill
   in by hand."
  [{:keys [session params] :as ctx}]
  (let [v (stored-values ctx (:uid session))]
    (form ctx (if (= "manual" (:mode params)) (dissoc v :payslip) v) nil)))

(defn upload
  "POST /app/salary/upload: read a payslip PDF in memory and return the form
   filled with it, for the person to check and save. Nothing is stored."
  [{:keys [session params] :as ctx}]
  (let [bs      (get-in params [:payslip :bytes])
        current (stored-values ctx (:uid session))]
    (if (or (nil? bs) (zero? (alength ^bytes bs)))
      (form ctx current {:error :no-file})
      (let [{:keys [error] :as read} (payslips/read-payslip-pdf bs)]
        (if error
          (form ctx current {:error error})
          (form ctx (payslips/->form read current) {:read read}))))))

;; ---------------------------------------------------------------------------
;; The Payslip page, and the links to it from Budget and Tax

(defn- payslip-hero
  "What the payslip comes to: take-home pay, how PAYE compares, and gross
   pay, PAYE and the other deductions. Nothing until a salary is set (the
   form below asks for a payslip)."
  [ctx uid]
  (let [v (stored-values ctx uid)]
    (when (pos? (or (:salary v) 0))
      (let [slip (:payslip v)
            age  (:user/age (data/get-user ctx uid))
            p    (data/form->payslip v age)
            {:keys [gross paye deductions]} (payslip/estimate p)
            took (payslip/take-home (:take-home v) p)
            theirs (:paye slip)]
        (hero/card
         {:label (if slip (str "From your " (or (:run slip) "last") " payslip") "Your salary")
          :badge (when-let [d (:payday v)] (hero/badge (str "Paid on the " (ordinal d))))
          :value (rands took)
          :unit "take-home a month"
          :verdict (cond
                     (nil? theirs) nil
                     (< (Math/abs (double (- theirs paye))) 1) {:text "PAYE matches greed's estimate" :tone :good}
                     :else {:text (str "PAYE is " (rands (Math/abs (double (- theirs paye))))
                                       (if (> theirs paye) " more" " less") " than expected")
                            :tone :warn})
          :stats [["Gross pay" (rands gross)]
                  ["PAYE (tax)" (rands (or theirs paye))]
                  ["Other deductions" (rands (max 0 (- deductions paye)))]]})))))

(defn page
  "GET /app/payslip: the payslip, summed up, and the salary and deductions
   form on the page itself."
  [{:keys [session] :as ctx}]
  (ui/app
   ctx
   [:div {:class "space-y-7"}
    (headers/pages-heading ["Payslip"] "Upload your payslip: greed reads it, checks the tax, and uses your take-home pay in your budget.")
    (payslip-hero ctx (:uid session))
    [:div {:class "overflow-hidden rounded-xl ring-1 ring-zinc-200/70"} (form ctx)]]))

(defn strip
  "Budget: the salary in one line, with a link to the Payslip page."
  [{:keys [session] :as ctx} _next]
  (let [uid    (:uid session)
        f      (data/get-finances ctx uid)
        salary (:finances/salary f)
        p      (data/payslip-of ctx uid)
        took   (payslip/take-home (:finances/take-home f) p)]
    [:div {:id "salary" :class "flex flex-col gap-2 rounded-lg bg-white px-5 py-4 text-sm text-zinc-500 ring-1 ring-zinc-200/70 sm:flex-row sm:items-center sm:justify-between"}
     (if salary
       [:p [:span {:class "font-semibold text-zinc-900"} "Salary and deductions"] ": take-home "
        [:span {:class "font-semibold tabular-nums text-zinc-900"} (rands took)]
        (if-let [slip (:finances/payslip f)]
          (str ", from your " (or (:run slip) "last") " payslip.")
          ", from the salary you entered.")]
       [:p [:span {:class "font-semibold text-zinc-900"} "Salary and deductions"] ": upload your payslip to add your income."])
     [:a {:href "/app/payslip"
          :class "flex-shrink-0 font-medium text-zinc-900 underline underline-offset-2 hover:text-brand-700"}
      (if salary "Change on Payslip" "Go to Payslip")]]))

(defn tax-link
  "Tax: the salary and deductions the estimate uses, in one line, with a link
   to the Payslip page."
  [{:keys [session] :as ctx}]
  (let [uid    (:uid session)
        f      (data/get-finances ctx uid)
        salary (:finances/salary f)
        p      (data/payslip-of ctx uid)
        parts  (cond-> []
                 (pos? (:pension p))   (conj "pension")
                 (pos? (:medical p))   (conj "medical aid")
                 (pos? (:ra-annual p)) (conj "RA")
                 (seq (:others p))     (conj "other deductions"))]
    [:div {:class "flex flex-col gap-2 rounded-lg bg-white px-5 py-4 text-sm text-zinc-500 ring-1 ring-zinc-200/70 sm:flex-row sm:items-center sm:justify-between"}
     (if salary
       [:p "Based on your gross salary of "
        [:span {:class "font-semibold tabular-nums text-zinc-900"} (rands salary)]
        (if (seq parts)
          (str ", with " (str/join ", " parts) ".")
          ", with no deductions added.")]
       [:p "Upload your payslip to see what SARS takes."])
     [:a {:href "/app/payslip"
          :class "flex-shrink-0 font-medium text-zinc-900 underline underline-offset-2 hover:text-brand-700"}
      (if salary "Change on Payslip" "Upload your payslip")]]))

(defn save
  "POST /app/salary/save."
  [{:keys [params] :as ctx}]
  (data/save-payslip! ctx)
  {:status 303
   :headers {"location" (str (next-path (:next params)) "?alert=salary-saved")}})
