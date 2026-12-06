(ns com.greed.ui.app.business-home
  "A business's home (/app while a business is chosen), tax first: its tax
   for the year, the next SARS date, VAT and spending at a glance; then
   what's coming up and the plan; then money in and out over recent months
   and where it went."
  (:require [clojure.string :as str]
            [com.greed.ui :as ui]
            [com.greed.data.core :as data]
            [com.greed.ui.components.alerts :as alerts]
            [com.greed.ui.components.home :as home]
            [com.greed.ui.components.shared :as shared]
            [com.greed.ui.components.stats :as stats]
            [com.greed.ui.components.hero :as hero]
            [com.greed.ui.app.company-tax :as company-tax]
            [com.greed.utilities.company-tax :as ct]
            [com.greed.utilities.core :as utilities]
            [com.greed.utilities.vat :as vat])
  (:import [java.time LocalDate]
           [java.time.format DateTimeFormatter]
           [java.time.temporal ChronoUnit]))

;; ---------------------------------------------------------------------------
;; Helpers

(defn- whole [cents] (utilities/whole->rands (/ cents 100.0)))
(defn- rands [r] (utilities/whole->rands r))
(defn- pct [part total] (if (pos? total) (min 100 (Math/round (* 100.0 (/ (double part) total)))) 0))

(defn coming-up
  "What is due to SARS next, from the budget: the current VAT period's
   VAT201 for a VAT vendor, and a (Pty) Ltd's next provisional tax payment.
   [{:what :due :amount :note}], soonest first; amounts in cents."
  [{:business/keys [entity-type vat-registered vat-category year-end-month sbc]} items ^LocalDate today]
  (sort-by :due
           (concat
            (when (and vat-registered vat-category)
              (let [p (vat/period vat-category today)
                    {:keys [net]} (vat/budget-estimate items (:months p))]
                [{:what "VAT201" :due (:due p) :amount net
                  :note (str "VAT for " (.format ^LocalDate (:start p) (DateTimeFormatter/ofPattern "MMM"))
                             (when (> (:months p) 1) (str " to " (.format ^LocalDate (:end p) (DateTimeFormatter/ofPattern "MMM")))))}]))
            (when (= :pty-ltd entity-type)
              (let [fy    (ct/financial-year (or year-end-month 2) today)
                    tax   (ct/tax (/ (ct/budget-taxable items vat-registered) 100.0) sbc (:end fy))
                    half  (Math/round (/ tax 2.0))
                    {first-due :first second-due :second} (ct/provisional-dates fy)
                    upcoming (cond (not (.isBefore ^LocalDate first-due today)) {:due first-due :amount (* 100 half) :n "First"}
                                   (not (.isBefore ^LocalDate second-due today)) {:due second-due :amount (* 100 (- tax half)) :n "Second"})]
                (when upcoming
                  [{:what (str (:n upcoming) " provisional tax payment") :due (:due upcoming) :amount (:amount upcoming)
                    :note "Company income tax for the year, from the budget"}]))))))

;; ---------------------------------------------------------------------------
;; Sections

;; ---------------------------------------------------------------------------
;; Page

(defn- upcoming-events
  "The profile's own dated events from today, as Coming up rows."
  [events today]
  (for [{:event/keys [title date type done]} events
        :when (and date (not done))
        :let [d (LocalDate/parse date)]
        :when (not (.isBefore d today))]
    {:what title :due d :note (case type :bill "Bill" :income "Payment in" :todo "To do" "Event")}))

(defn- tax-hero
  "A business's Home hero, led by tax: a company's tax for the year and
   whether enough is put away, or for a sole proprietor or partnership the
   profit its owners are taxed on. Then the next SARS date, VAT this period,
   and money out on the latest statement."
  [{:business/keys [entity-type vat-registered vat-category year-end-month sbc] :as business} items rows month]
  (let [today    (LocalDate/now)
        pty?     (= :pty-ltd entity-type)
        fy       (ct/financial-year (or year-end-month 2) today)
        taxable  (/ (ct/budget-taxable items vat-registered) 100.0)
        tax      (when pty? (ct/tax taxable sbc (:end fy)))
        put-away (when pty? (* 12 (/ (company-tax/tax-set-aside items) 100.0)))
        sars     (first (filter #(or (str/includes? (:what %) "VAT201") (str/includes? (:what %) "provisional")) rows))
        days     (when sars (.between ChronoUnit/DAYS today (:due sars)))
        vat-net  (when (and vat-registered vat-category)
                   (:net (vat/budget-estimate items (:months (vat/period vat-category today)))))
        spent    (when month (reduce + 0 (map #(or (:statement-summary/money-out-cents %) 0) (:summaries month))))]
    (hero/card
     {:label (if pty?
               (str "Company tax, year to " (.format ^LocalDate (:end fy) (DateTimeFormatter/ofPattern "MMM yyyy")))
               "Profit this year")
      :value (rands (if pty? tax taxable))
      :unit (if pty? "from the budget" "taxed on the owners' own returns")
      :verdict (cond
                 (and pty? (pos? tax) (not (pos? put-away))) {:text "Nothing put away for it yet" :tone :warn}
                 (and pty? (pos? tax) (< put-away tax)) {:text (str (rands (- tax put-away)) " short") :tone :warn}
                 (and pty? (pos? tax)) {:text "Enough put away" :tone :good}
                 pty? {:text "No tax expected" :tone :good}
                 :else nil)
      :stats [["Next SARS date"
               (if sars (str (:what sars) " · " (.format ^LocalDate (:due sars) (DateTimeFormatter/ofPattern "d MMM"))) "None coming")
               (when (and days (<= days 7)) "text-rose-600")]
              (if vat-net
                ["VAT this period" (if (neg? vat-net) (str (whole (- vat-net)) " back") (whole vat-net)) nil :vat-to-pay]
                ["VAT" "Not registered" "text-zinc-400"])
              (if month
                [(str "Spent in " (home/month-name (:month month) "MMMM")) (whole spent) nil :money-out]
                ["Spent" "Upload a statement" "text-zinc-400"])]
      :footer [:div {:class "mt-5 flex flex-wrap justify-end gap-x-5 gap-y-2"}
               (for [[href label] (cond-> [["/app/tax" "See its tax"]]
                                    vat-registered (conj ["/app/vat" "VAT"])
                                    true (conj ["/app/statements" "Its statements"]))]
                 [:a {:href href :class "inline-flex items-center gap-1 text-sm font-medium text-zinc-900 underline-offset-4 hover:underline"}
                  label [:span {:aria-hidden "true"} "→"]])]})))

(defn page
  "GET /app while a business is chosen: the same Home as Personal, with
   the business's money."
  [{:keys [session params] :as ctx} {:xt/keys [id] :as business}]
  (let [user        (data/get-user ctx (:uid session))
        today       (LocalDate/now)
        items       (data/get-business-budget-items ctx id)
        plan        (data/get-budget-data (data/items-for-month items (data/current-month)))
        summaries   (data/get-statement-summaries ctx {:business-id id})
        month       (home/latest-month summaries)
        month-items (when month (data/items-for-month items (:month month)))
        items-by-id (into {} (map (juxt :xt/id identity)) month-items)
        goals       (data/get-goals ctx {:business-id id})
        rows        (take 4 (sort-by :due (concat (coming-up business items today)
                                                  (upcoming-events (data/get-events ctx {:business-id id}) today))))
        owner?      (= :owner (:business-member/role business))]
    (ui/app
     ctx
     [:div {:class "space-y-7"}
      (home/heading user (str (:business/name business) " · " (data/entity-types (:business/entity-type business))))
      ;; tax first: what greed is about
      (tax-hero business items rows month)
      [:div
       (stats/section-header "What's next" :href "/app/finances/" :link-label "Open Budget")
       [:div {:class "grid grid-cols-1 items-stretch gap-4 lg:grid-cols-2"}
        (home/due-card rows {:sub "SARS dates estimated from the budget, and the business's own dates."
                             :empty (if (= :pty-ltd (:business/entity-type business))
                                      "Set the financial year in Settings to see provisional tax dates."
                                      "Nothing coming up. Add dates on the Calendar.")
                             :links (cond-> [["/app/tax" "Tax"]]
                                      (:business/vat-registered business) (conj ["/app/vat" "VAT"])
                                      true (conj ["/app/calendar" "Calendar"]))})
        (home/plan-card plan home/business)]]
      (when month
        [:div
         (stats/section-header "From the bank statements" :href "/app/statements" :link-label "Open Statements")
         [:div {:class "grid grid-cols-1 items-stretch gap-4 lg:grid-cols-5"}
          [:div {:class "lg:col-span-3"} (home/flow-card (home/monthly-flow summaries 6))]
          [:div {:class "lg:col-span-2"} (home/costs-card (:summaries month))]]])])))
