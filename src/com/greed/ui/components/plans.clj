(ns com.greed.ui.components.plans
  "The three plans side by side, shared by /pricing and the app's Plan page:
   name, price for the chosen interval, what it adds, and one action each."
  (:require [com.greed.data.plans :as plans]
            [com.greed.utilities.core :as utilities]))

(def features
  {:free     {:line "Your tax, from your payslip."
              :items ["Tax from your PaySpace payslip, PAYE checked"
                      "Your deductions: pension, medical aid, RA"
                      "One statement month"
                      "Budget, goals, calendar and insights"
                      "Income tax and bonus calculators"]}
   :premium  {:line "Your return, and every rand after tax."
              :items ["Everything in Free"
                      "ITR12 return simulator: refund or amount owed"
                      "Unlimited statements: FNB and Standard Bank"
                      "Every month in Statements"
                      "Planned against spent, month by month"]}
   :business {:line "Your tax and your business's, in one account."
              :items ["Company tax and provisional payments"
                      "VAT for each period, with the VAT201 date"
                      "Business income on your personal Tax page"
                      "Invite a partner or bookkeeper"
                      "Everything in Premium for your own money too"]}})

(defn rands
  "4900 -> \"R49\", 49050 -> \"R490.50\"."
  [cents]
  (if (zero? (mod cents 100))
    (utilities/whole->rands (quot cents 100))
    (format "R%,.2f" (/ cents 100.0))))

(defn price-line
  "[big small] for a tier and interval, e.g. [\"R49\" \"a month\"]."
  [tier interval]
  (if (= :free tier)
    ["R0" "for ever"]
    (let [cents (plans/price tier interval)]
      [(rands cents) (if (= :yearly interval) "a year" "a month")])))

(defn interval-switch
  "Monthly or yearly, as two links (works without script)."
  [href interval]
  [:div {:role "group" :aria-label "Billing period" :class "inline-flex gap-1 rounded-full bg-white p-1 ring-1 ring-zinc-200/70"}
   (for [[k label] [[:monthly "Monthly"] [:yearly "Yearly · 2 months free"]]]
     [:a {:href (str href "?interval=" (name k))
          :aria-current (when (= k interval) "true")
          :class (str "rounded-full px-4 py-1.5 text-sm font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-zinc-400 "
                      (if (= k interval) "bg-zinc-900 text-white" "text-zinc-600 hover:text-zinc-900"))}
      label])])

(defn interval-of [params]
  (if (= "yearly" (:interval params)) :yearly :monthly))

(defn cards
  "One card per tier. `action` is (fn [tier] hiccup-or-nil) for its button;
   `current` the tier to mark as the person's own; `tiers` which tiers to
   show (all of them unless given, e.g. only Business inside a business)."
  [{:keys [interval current action tiers]}]
  [:div {:class (if (= 1 (count (or tiers plans/tiers)))
                  "grid max-w-md grid-cols-1 gap-5"
                  "grid grid-cols-1 gap-5 lg:grid-cols-3")}
   (for [tier (or tiers plans/tiers)
         :let [{:keys [line items]} (features tier)
               [big small] (price-line tier interval)
               ;; a paid plan of your own is the one picked out; otherwise Premium
               own-paid? (contains? #{:premium :business} current)
               featured? (if own-paid? (= tier current) (= :premium tier))]]
     [:section {:aria-labelledby (str "tier-" (name tier))
                :class (str "relative flex flex-col rounded-3xl bg-white p-7 transition duration-300 "
                            (if featured?
                              "ring-2 ring-brand-600 shadow-[0_30px_60px_-30px_rgba(15,107,79,.45)]"
                              "ring-1 ring-zinc-200/70 hover:shadow-card-hover"))}
      [:div {:class "flex items-center gap-2"}
       [:h3 {:id (str "tier-" (name tier)) :class "text-lg font-semibold tracking-[-0.01em] text-zinc-900"} (plans/tier-name tier)]
       [:div {:class "flex-1"}]
       (cond
         (= tier current) [:span {:class "rounded-full bg-brand-50 px-2.5 py-1 text-xs font-semibold text-brand-700 ring-1 ring-brand-600/20"} "Your plan"]
         (and featured? (not own-paid?)) [:span {:class "rounded-full bg-brand-600 px-2.5 py-1 text-xs font-semibold text-white"} "Most popular"])]
      [:p {:class "mt-1 text-sm text-zinc-600"} line]
      [:p {:class "mt-5 flex items-baseline gap-1.5"}
       [:span {:class "text-4xl font-semibold tracking-[-0.03em] tabular-nums text-zinc-900"} big]
       [:span {:class "text-sm font-medium text-zinc-500"} small]]
      (when (and (= :yearly interval) (not= :free tier))
        [:p {:class "mt-1 text-xs text-zinc-500"}
         (str "That is " (rands (quot (plans/price tier :yearly) 12)) " a month.")])
      [:ul {:class "mt-6 flex-1 space-y-2.5 text-sm text-zinc-700"}
       (for [i items]
         [:li {:class "flex gap-2.5"}
          [:span {:aria-hidden "true" :class "mt-0.5 flex h-4 w-4 flex-shrink-0 items-center justify-center rounded-full bg-brand-50 text-[10px] font-bold text-brand-700"} "✓"]
          i])]
      [:div {:class "mt-7"} (action tier)]])])
