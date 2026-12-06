(ns com.greed.ui.app.dashboard
  (:require [com.core :as c]
            [com.greed.ui :as ui]
            [com.greed.data.core :as data]
            [com.greed.ui.app.business-home :as business-home]
            [com.greed.core :as c.greed]
            [com.greed.ui.components.stats :as stats]
            [com.greed.ui.components.cards :as cards]
            [com.greed.ui.components.alerts :as alerts]
            [com.greed.ui.components.headers :as headers]
            [com.greed.ui.components.home :as home]
            [com.greed.utilities.core :as utilities]
            [com.greed.utilities.payslip :as payslip]
            [com.greed.utilities.time :as u.time]
            [com.greed.ui.components.hero :as hero]
            [com.greed.ui.app.tools :as tax-tools]))

(defn- core-hero
  "Home's hero: the three things greed is about, at a glance. What you take
   home and whether the PAYE on your payslip checks out, what SARS takes and
   what your deductions save, and what the latest statement says you spent.
   Without a salary yet, the way in: upload a payslip."
  [ctx user-id finances month]
  (let [p (data/payslip-of ctx user-id)]
    (if-not (pos? (or (:gross p) 0))
      (hero/empty-card
       {:label "Start here"
        :title "Upload your payslip to see what SARS takes, and what you keep."
        :body "greed reads your PaySpace payslip, checks the tax on it, and works out your deductions. Then a bank statement shows where the rest goes. Files are read, never kept."
        :actions [["Upload your payslip" "/app/payslip"] ["Upload a statement" "/app/statements"]]})
      (let [{:keys [paye]} (payslip/estimate p)
            without (:paye (payslip/estimate (assoc p :pension 0 :ra-from-salary? false :medical-from-salary? false)))
            saves   (max 0.0 (- without paye))
            took    (payslip/take-home (:finances/take-home finances) p)
            slip    (:finances/payslip finances)
            theirs  (:paye slip)
            spent   (when month (reduce + 0 (map #(or (:statement-summary/money-out-cents %) 0) (:summaries month))))]
        (hero/card
         {:label (if slip (str "From your " (or (:run slip) "last") " payslip") "Your pay")
          :value (utilities/whole->rands took)
          :unit "take-home a month"
          :verdict (cond
                     (nil? theirs) {:text "Estimated from your salary" :tone :neutral}
                     (< (Math/abs (double (- theirs paye))) 1) {:text "PAYE checks out" :tone :good}
                     :else {:text "PAYE differs from the estimate" :tone :warn})
          :stats [["SARS takes" (str (utilities/whole->rands (or theirs paye)) " a month") nil :tax-per-rand]
                  (if (pos? (Math/round saves))
                    ["Deductions save you" (str (utilities/whole->rands saves) " a month") nil :deductions]
                    ["Deductions" "None added" "text-zinc-400" :deductions])
                  (if month
                    [(str "Spent in " (home/month-name (:month month) "MMMM")) (utilities/whole->rands (/ spent 100.0)) nil :money-out]
                    ["Spent" "Upload a statement" "text-zinc-400"])]
          :footer [:div {:class "mt-5 flex flex-wrap justify-end gap-x-5 gap-y-2"}
                   (for [[href label] [["/app/tax" "See your tax"] ["/app/payslip" "Your payslip"] ["/app/statements" "Your statements"]]]
                     [:a {:href href :class "inline-flex items-center gap-1 text-sm font-medium text-zinc-900 underline-offset-4 hover:underline"}
                      label [:span {:aria-hidden "true"} "→"]])]})))))

(defn- personal-page [{:keys [session params] :as ctx}]
  (let [user-id            (:uid session)
        user               (data/get-user ctx user-id)
        finances           (data/get-finances ctx user-id)
        budget-items       (data/get-budget-items ctx user-id)
        payday             (:finances/payday finances)
        events             (data/get-events ctx user-id)
        summaries          (data/get-statement-summaries ctx user-id)
        month              (home/latest-month summaries)
        ;; the plan for this month: monthly items and this month's statement items
        plan               (data/get-budget-data (data/items-for-month budget-items (data/current-month)))
        today              (java.time.LocalDate/now)
        next-pd            (u.time/next-payday today payday)
        p                  (data/payslip-of ctx user-id)
        filing             (tax-tools/next-filing-deadline)
        rows               (take 4 (sort-by :due
                                            (concat
                                             (when filing
                                               [{:what "Tax return (ITR12)" :due (second filing)
                                                 :note (str (first filing) " file by this date")}])
                                             (when next-pd
                                               [{:what "Payday" :due next-pd :note "Salary"
                                                 :amount (when (pos? (or (:gross p) 0))
                                                           (* 100 (payslip/take-home (:finances/take-home finances) p)))}])
                                             (for [{:event/keys [title date type done]} events
                                                   :when (and date (not done))
                                                   :let [d (java.time.LocalDate/parse date)]
                                                   :when (not (.isBefore d today))]
                                               {:what title :due d
                                                :note (case type :bill "Bill" :income "Payment in" :todo "To do" "Event")}))))]
    (ui/app
     ctx
     [:div {:class "space-y-7"}
      (home/heading user "Personal")

      ;; tax, payslip and statements first: what greed is about
      (core-hero ctx user-id finances month)

      [:div
       (stats/section-header "What's next" :href "/app/finances/" :link-label "Open Budget")
       [:div {:class "grid grid-cols-1 items-stretch gap-4 lg:grid-cols-2"}
        (home/due-card rows {:sub "Tax deadlines, your next payday, and the dates on your calendar."
                             :empty "Nothing coming up. Upload your payslip to set your payday, or add dates on the Calendar."
                             :links [["/app/tax" "Tax"] ["/app/calendar" "Calendar"]]})
        (home/plan-card plan home/personal)]]

      (when month
        [:div
         (stats/section-header "From the bank statements" :href "/app/statements" :link-label "Open Statements")
         [:div {:class "grid grid-cols-1 items-stretch gap-4 lg:grid-cols-5"}
          [:div {:class "lg:col-span-3"} (home/flow-card (home/monthly-flow summaries 6))]
          [:div {:class "lg:col-span-2"} (home/costs-card (:summaries month))]]])])))

(defn page
  "GET /app: the business's home while a business is chosen, else the
   personal dashboard."
  [ctx]
  (if-let [business (data/session-business ctx)]
    (business-home/page ctx business)
    (personal-page ctx)))
