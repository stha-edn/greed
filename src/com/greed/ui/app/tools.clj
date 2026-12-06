(ns com.greed.ui.app.tools
  "The personal Tax page, greed's front page: what SARS takes from your pay,
   what goes into that (payslip, deductions, statements), your tax return,
   what your businesses add, how it's worked out, and calculators to try
   other numbers."
  (:require [clojure.string :as str]
            [com.core :as c]
            [com.greed.core :as c.greed]
            [com.greed.data.core :as data]
            [com.greed.utilities.payslip :as payslip]
            [com.greed.data.plans :as plans]
            [com.greed.ui :as ui]
            [com.greed.ui.tools.core :as tools]
            [com.greed.ui.components.headers :as headers]
            [com.greed.ui.components.shared :as shared]
            [com.greed.ui.components.stats :as stats]
            [com.greed.ui.components.svgs :as svgs]
            [com.greed.ui.app.owner-tax :as owner-tax])
  (:import [java.time LocalDate]
           [java.time.format DateTimeFormatter]))

(def ^:private card "rounded-lg bg-white ring-1 ring-zinc-200/70")

;; ---------------------------------------------------------------------------
;; What goes into your tax

(defn- step [done? title detail href action]
  [:li {:class "flex items-start gap-3 py-3 first:pt-0 last:pb-0 sm:flex-col sm:gap-2 sm:py-0"}
   [:span {:class (str "mt-0.5 flex h-6 w-6 flex-shrink-0 items-center justify-center rounded-full text-xs font-semibold ring-1 "
                       (if done? "bg-brand-50 text-brand-700 ring-brand-600/20" "bg-white text-zinc-400 ring-zinc-300"))}
    (if done? (svgs/check {:class "h-3.5 w-3.5"}) "·")]
   [:div {:class "min-w-0"}
    [:p {:class "text-sm font-semibold text-zinc-900"} title]
    [:p {:class "mt-0.5 text-xs leading-relaxed text-zinc-500"} detail]
    [:a {:href href :class "mt-1.5 inline-block text-sm font-medium text-brand-700 hover:text-brand-800"} action " →"]]])

(defn- deductions-of [p]
  (cond-> []
    (pos? (:pension p))   (conj "pension")
    (pos? (:medical p))   (conj "medical aid")
    (pos? (:ra-annual p)) (conj "an RA")))

(defn inputs
  "The three things greed works your tax out from, ticked when done."
  [ctx user-id finances]
  (let [p     (data/payslip-of ctx user-id)
        slip  (:finances/payslip finances)
        ded   (deductions-of p)
        months (count (distinct (keep :statement-summary/month (data/get-statement-summaries ctx user-id))))]
    [:section {:class (str card " p-6") :aria-labelledby "inputs-h"}
     [:h2 {:id "inputs-h" :class "text-sm font-semibold tracking-tight text-zinc-900"} "Your tax inputs"]
     [:p {:class "mt-0.5 text-xs text-zinc-500"} "What greed works your tax out from. The more you add, the closer the figures."]
     [:ol {:class "mt-5 divide-y divide-zinc-100 sm:grid sm:grid-cols-3 sm:gap-6 sm:divide-y-0"}
      (step (some? (:finances/salary finances))
            "Your payslip"
            (cond slip (str "Read from your " (or (:run slip) "last") " payslip.")
                  (:finances/salary finances) "Entered by hand. Upload your payslip to check the PAYE."
                  :else "Upload it and greed reads your salary, PAYE and deductions.")
            "/app/payslip" (if (:finances/salary finances) "View payslip" "Upload your payslip"))
      (step (seq ded)
            "Your deductions"
            (if (seq ded)
              (str "Applied: " (str/join ", " ded) ". They lower the tax taken each month.")
              "Pension, medical aid and an RA lower your tax. Most come from your payslip.")
            "/app/payslip" (if (seq ded) "Check them" "Add deductions"))
      (step (pos? months)
            "Your bank statements"
            (if (pos? months)
              (str months (if (= 1 months) " month" " months") " read: see where the rest of your money goes.")
              "Upload one to see where the rest of your money goes after tax.")
            "/app/statements" (if (pos? months) "See statements" "Upload a statement"))]]))

;; ---------------------------------------------------------------------------
;; Your tax return

(defn- fmt [^LocalDate d] (.format d (DateTimeFormatter/ofPattern "d MMMM yyyy")))

(defn next-filing-deadline
  "The filing season's next deadline from today, as [who LocalDate], or nil
   once the season has closed."
  []
  (let [{:keys [non-provisional provisional]} (:filing-season (c/get-tax-returns-config))
        today (LocalDate/now)]
    (first (filter #(not (.isBefore ^LocalDate (second %) today))
                   (keep (fn [[who d]] (when d [who (LocalDate/parse d)]))
                         [["Non-provisional taxpayers" non-provisional]
                          ["Provisional taxpayers" provisional]])))))

(defn- return-card
  "The ITR12 simulator, up front: the return is where a refund or a bill
   shows up. With the filing season's next deadline."
  [premium?]
  (let [{:keys [year]} (:filing-season (c/get-tax-returns-config))
        next (next-filing-deadline)]
    [:section {:class (str card " flex flex-col gap-5 p-6 sm:flex-row sm:items-center sm:justify-between")
               :aria-labelledby "return-h"}
     [:div {:class "min-w-0"}
      [:div {:class "flex flex-wrap items-center gap-2"}
       [:h2 {:id "return-h" :class "text-base font-semibold tracking-tight text-zinc-900"}
        (str "Your " (or year "") " tax return (ITR12)")]
       (when-not premium?
         [:span {:class "rounded-full bg-brand-50 px-2.5 py-1 text-xs font-semibold text-brand-700 ring-1 ring-brand-600/20"} "Premium"])]
      [:p {:class "mt-1 max-w-[60ch] text-sm leading-relaxed text-zinc-600"}
       "Simulate your return with medical aid credits, RA contributions and travel allowances, and see whether you're due a refund or will owe SARS."]
      [:p {:class "mt-2 text-xs font-medium text-zinc-500"}
       (if next
         (str (first next) " file by " (fmt (second next)) ".")
         "This year's filing season has closed.")]]
     (shared/btn :variant :dark :size :md :class "flex-shrink-0"
                 :href (if premium? "/app/tax/tax-returns" "/app/plan?alert=need-premium-returns")
                 (if premium? "Simulate your return" "See plans"))]))

;; ---------------------------------------------------------------------------
;; The page

(defn page [ctx]
  (let [user-id         (:uid (:session ctx))
        user            (data/get-user ctx user-id)
        finances        (data/get-finances ctx user-id)
        income-tax-data (c.greed/get-income-tax-data user finances)
        tax-profile     (data/get-tax-profile ctx user-id)
        has-income?     (pos? (or (:annual-income income-tax-data) 0))
        premium?        (plans/at-least? ctx user-id :premium)
        biz             (owner-tax/section ctx user (:annual-income income-tax-data))]
    (ui/app
     ctx
     [:div {:class "space-y-7"}
      (headers/pages-heading ["Tax"] "What SARS takes from your pay, what you can claim back, and what your businesses add.")
      (let [p (data/payslip-of ctx user-id)]
        (stats/tax-hero p (payslip/take-home (:finances/take-home finances) p)
                        :run (some-> finances :finances/payslip :run)))
      (inputs ctx user-id finances)
      (return-card premium?)
      (when biz
        [:div
         (stats/section-header "Your businesses")
         biz])
      (when has-income?
        [:div
         (stats/section-header "How it's worked out")
         [:div {:class "space-y-4"}
          (stats/tax-readiness income-tax-data tax-profile)
          (stats/tax-bracket-breakdown income-tax-data)]])
      (tools/tools)])))
