(ns com.greed.ui.pages.home
  "Home page, tax first: a deep green hero with the app's Tax and Payslip
   pages on a laptop and a phone, then what greed does (tax, payslip,
   statements, your return) as a bento grid of real app cards, how it works,
   the take-home calculator, the business side, the plans and a closing
   call to action. Product pictures are built from the app's own
   components (hero/bars, marketing/shot) with sample figures that add up,
   so the page always looks like the product."
  (:require [clojure.string :as string]
            [com.biffweb :as biff]
            [com.core :as c]
            [com.greed.utilities.core :as utilities]
            [com.greed.utilities.tax :as tax]
            [com.greed.data.plans :as plans]
            [com.greed.ui.components.hero :as hero]
            [com.greed.ui.components.marketing :as m]
            [com.greed.ui.components.plans :as plan-cards]
            [com.greed.ui.components.svgs :as svgs]))

;; ---------------------------------------------------------------------------
;; Data

(def ^:private sample-salary
  "Monthly salary the page opens on. Matches the sample fragments below."
  25000)

(defn- tax-config-json
  "The SARS tables the server uses (config/tax.edn), handed to the hero's
   calculator so the page and the product never disagree."
  [cfg]
  (let [brackets (:tax-brackets cfg)
        {:keys [primary secondary]} (:rebates cfg)]
    (str "{\"brackets\":["
         (string/join "," (for [{:keys [threshold rate base-tax]} brackets]
                            (str "[" threshold "," rate "," base-tax "]")))
         "],\"primary\":" (or primary 0)
         ",\"secondary\":" (or secondary 0) "}")))

(defn- monthly-take-home [cfg monthly age]
  (let [{:keys [net-tax]} (tax/calculate-income-tax (* 12 monthly) age cfg)
        monthly-tax (/ (double net-tax) 12)]
    {:keep (- monthly monthly-tax)
     :tax monthly-tax
     :cents (Math/round (* 100 (/ (double net-tax) (* 12 monthly))))}))



;; ---------------------------------------------------------------------------
;; The app, drawn small: a laptop on Tax and a phone on Payslip, with sample
;; figures that add up: R30,000 gross and R2,250 pension give R4,096 PAYE
;; (R4,681 without the pension), R177.12 UIF and R23,477 take-home.

(defn- mini-nav [active]
  [:div {:class "hidden w-36 flex-shrink-0 border-r border-zinc-200 bg-zinc-50 p-3 sm:block"}
   [:div {:class "mb-4 h-6 w-6 rounded-md bg-brand-600"}]
   (for [l ["Home" "Tax" "Payslip" "Statements" "Budget"]]
     [:div {:class (str "mb-1 rounded-md px-2 py-1.5 text-[11px] font-medium "
                        (if (= l active) "bg-white text-zinc-900 shadow-card ring-1 ring-zinc-200/70" "text-zinc-500"))}
      l])])

(defn- laptop []
  [:div {:class "relative mx-auto w-full max-w-[640px]"}
   [:div {:class "rounded-t-[16px] bg-zinc-900 p-[7px] shadow-[0_40px_80px_-20px_rgba(0,0,0,.55)] ring-1 ring-white/10"}
    [:div {:class "aspect-[16/10] overflow-hidden rounded-[10px] bg-zinc-50 sm:aspect-auto"}
     [:div {:class "flex h-7 items-center gap-1.5 border-b border-zinc-200 bg-white px-3"}
      [:span {:class "h-2 w-2 rounded-full bg-rose-400"}] [:span {:class "h-2 w-2 rounded-full bg-amber-400"}] [:span {:class "h-2 w-2 rounded-full bg-brand-400"}]
      [:span {:class "mx-auto rounded-md bg-zinc-100 px-8 py-0.5 text-[10px] text-zinc-500"} "mygreed.co.za/app/tax"]]
     ;; Below sm the screen keeps its shape and the app is drawn at desktop
     ;; width, scaled down, so it doesn't reflow into a tall narrow screen.
     [:div {:class "flex w-[950px] [zoom:0.42] min-[480px]:[zoom:0.55] sm:w-auto sm:[zoom:0.66]"}
      (mini-nav "Tax")
      [:div {:class "min-w-0 flex-1 space-y-4 p-5"}
       [:p {:class "text-xl font-semibold tracking-tight text-zinc-900"} "Tax"]
       (m/shot {:label "From your November - 2026 payslip" :badge "2026/27" :value "R4,096" :unit "to SARS a month"
                :verdict {:text "14% of your income" :tone :neutral}
                :stats [["Take-home a month" "R23,477"] ["Deductions save you" "R585 a month"] ["Tax this year" "R49,152"]]})
       [:div {:class "rounded-lg bg-white p-4 ring-1 ring-zinc-200/70"}
        [:p {:class "text-[13px] font-semibold text-zinc-900"} "Your tax inputs"]
        [:div {:class "mt-3 grid grid-cols-3 gap-3"}
         (for [[t d] [["Your payslip" "Read from your November - 2026 payslip"]
                      ["Your deductions" "Applied: pension"]
                      ["Your bank statements" "3 months read"]]]
           [:div
            [:p {:class "flex items-center gap-1.5 text-[11px] font-semibold text-zinc-900"}
             [:span {:class "flex h-4 w-4 items-center justify-center rounded-full bg-brand-50 text-brand-700 ring-1 ring-brand-600/20"} (svgs/check {:class "h-2.5 w-2.5"})]
             t]
            [:p {:class "mt-1 text-[11px] text-zinc-500"} d]])]]]]]]
   [:div {:class "relative mx-auto h-3 w-[112%] -translate-x-[5.4%] rounded-b-2xl bg-gradient-to-b from-zinc-300 to-zinc-500 shadow-[0_20px_40px_-10px_rgba(0,0,0,.6)]"}
    [:div {:class "mx-auto h-1.5 w-24 rounded-b-lg bg-zinc-400/80"}]]])

(defn- phone []
  [:div {:class "float w-[100px] rounded-[1.3rem] bg-zinc-900 p-[5px] shadow-[0_30px_60px_-15px_rgba(0,0,0,.6)] ring-1 ring-white/15 min-[480px]:w-[140px] sm:w-[210px] sm:rounded-[2.2rem] sm:p-[7px]"}
   [:div {:class "relative aspect-[9/19] overflow-hidden rounded-[1rem] bg-zinc-50 sm:aspect-auto sm:rounded-[1.8rem]"}
    [:div {:class "absolute left-1/2 top-1 z-10 h-2.5 w-9 -translate-x-1/2 rounded-full bg-zinc-900 sm:top-1.5 sm:h-4 sm:w-16"}]
    [:div {:class "w-[350px] space-y-3 p-4 pt-8 [zoom:0.26] min-[480px]:[zoom:0.37] sm:w-auto sm:[zoom:0.56]"}
     [:p {:class "text-lg font-semibold tracking-tight text-zinc-900"} "Payslip"]
     (m/shot {:label "From your November - 2026 payslip" :value "R23,477" :unit "take-home a month"
              :verdict {:text "PAYE checks out" :tone :good}
              :stats [["Gross pay" "R30,000"] ["PAYE" "R4,096"] ["Other" "R2,427"]]})
     [:div {:class "rounded-lg bg-white p-4 ring-1 ring-zinc-200/70"}
      (for [[l v] [["Gross pay" "R30,000"] ["Pension fund" "R2,250"] ["Net pay" "R23,477"]]]
        [:div {:class "flex items-center justify-between gap-2 py-1.5"}
         [:span {:class "text-xs text-zinc-600"} l]
         [:span {:class "flex items-center gap-1.5"}
          [:span {:class "rounded-full bg-brand-50 px-1.5 py-0.5 text-[10px] font-medium text-brand-700 ring-1 ring-brand-600/15"} "From payslip"]
          [:span {:class "text-xs font-semibold tabular-nums text-zinc-900"} v]]])]]]])

(defn- devices []
  [:div {:class "relative pb-10 lg:pb-0"}
   (laptop)
   [:div {:class "absolute -bottom-6 right-0 sm:-bottom-2 sm:-right-4 lg:-bottom-10 lg:-right-8"} (phone)]
   ;; a floating notice, like the app's own
   [:div {:class "float-slow absolute -left-2 -top-6 hidden rounded-2xl bg-white/95 px-4 py-3 shadow-card-md ring-1 ring-zinc-200/70 backdrop-blur sm:block lg:-left-6"}
    [:p {:class "flex items-center gap-2 text-xs font-semibold text-zinc-900"}
     [:span {:class "flex h-6 w-6 items-center justify-center rounded-full bg-brand-50 text-brand-700"} (svgs/check {:class "h-3.5 w-3.5"})]
     "Payslip read"]
    [:p {:class "mt-0.5 pl-8 text-[11px] text-zinc-500"} "PAYE matches the SARS tables"]]])

;; ---------------------------------------------------------------------------
;; Hero

(defn- hero-section [signed-in?]
  [:section {:class "container mx-auto px-4 pt-4 sm:px-6"}
   [:div {:class "relative overflow-hidden rounded-[2rem] bg-brand-950 px-6 pb-16 pt-14 text-white sm:px-10 lg:px-14 lg:pb-24 lg:pt-20"}
    ;; light: two soft glows and a faint grid
    [:div {:aria-hidden "true" :class "pointer-events-none absolute -right-40 -top-40 h-[40rem] w-[40rem] rounded-full bg-brand-500/30 blur-[120px]"}]
    [:div {:aria-hidden "true" :class "pointer-events-none absolute -bottom-60 -left-40 h-[36rem] w-[36rem] rounded-full bg-brand-400/20 blur-[120px]"}]
    [:div {:aria-hidden "true" :class "hero-grid pointer-events-none absolute inset-0 opacity-[0.07]"}]
    [:div {:class "relative grid grid-cols-1 items-center gap-16 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.1fr)] lg:gap-14"}
     [:div
      [:a {:href "#features" :class "enter inline-flex items-center gap-2 rounded-full bg-white/10 py-1 pl-1 pr-3 text-xs font-medium text-brand-100 ring-1 ring-white/15 transition hover:bg-white/15"}
       [:span {:class "rounded-full bg-brand-400 px-2 py-0.5 font-semibold text-brand-950"} "New"]
       "Upload your payslip" [:span {:aria-hidden "true"} "→"]]
      [:h1 {:class "enter mt-6 max-w-[15ch] [text-wrap:balance] font-semibold text-white [font-size:clamp(40px,5vw,72px)] leading-[1] tracking-[-0.045em]" :style {"--d" "60ms"}}
       "Know what " [:span {:class "bg-gradient-to-r from-brand-200 to-brand-400 bg-clip-text text-transparent"} "SARS"] " takes, and where the rest goes."]
      [:p {:class "enter mt-6 max-w-[44ch] text-lg leading-relaxed text-brand-100/80 sm:text-xl" :style {"--d" "120ms"}}
       "Upload your payslip and greed checks the tax on it, works out your deductions and shows what you keep. Add a bank statement to see where the rest goes. For you and your business."]
      [:div {:class "enter mt-9 flex flex-wrap items-center gap-3" :style {"--d" "180ms"}}
       (if signed-in?
         [:a {:href "/app/tax" :class m/btn-white} "See your tax" [:span {:aria-hidden "true"} "→"]]
         [:a {:href "/signup" :class m/btn-white} "Start free" [:span {:aria-hidden "true"} "→"]])
       [:a {:href "#how" :class m/btn-glass} "See how it works"]]
      [:ul {:class "enter mt-9 flex flex-wrap gap-x-6 gap-y-2 text-sm text-brand-100/80" :style {"--d" "240ms"}}
       (for [t ["Free to start" (str (plans/trial-days) "-day trial, no card") "Payslips and statements never stored"]]
         [:li {:class "flex items-center gap-2"}
          [:span {:class "flex h-4 w-4 items-center justify-center rounded-full bg-brand-400/20 text-brand-300"} (svgs/check {:class "h-3 w-3"})]
          t])]]
     [:div {:class "enter" :style {"--d" "200ms"}} (devices)]]]])

;; ---------------------------------------------------------------------------
;; Trust strip

(defn- trust []
  [:section {:class "container mx-auto px-6 py-10 sm:py-14"}
   [:ul {:class "enter grid grid-cols-1 gap-4 sm:grid-cols-2 sm:gap-6 lg:grid-cols-4"}
    (for [[icon t l] [[(svgs/document-text) "Payslips" "PaySpace and most payslip PDFs, PAYE checked"]
                      [(svgs/percent-badge) "SARS 2026/27" "Income tax, VAT and company tax"]
                      [(svgs/banknotes) "FNB & Standard Bank" "PDF statements, read for you"]
                      [(svgs/heart) "Made in South Africa" "By a small local team"]]]
      [:li {:class "flex items-start gap-3"}
       [:span {:class "flex h-10 w-10 flex-shrink-0 items-center justify-center rounded-xl bg-brand-50 text-brand-700 ring-1 ring-brand-600/10"} icon]
       [:span
        [:span {:class "block text-[15px] font-semibold text-zinc-900"} t]
        [:span {:class "block text-sm text-zinc-500"} l]]])]])

;; ---------------------------------------------------------------------------
;; Bento: everything for your own money

(defn- tile [{:keys [class kicker title line d]} & body]
  [:div {:class (str "enter group relative flex flex-col overflow-hidden rounded-3xl p-6 ring-1 transition duration-300 hover:-translate-y-1 hover:shadow-card-hover sm:p-8 " (or class "bg-white ring-zinc-200/70"))
         :style {"--d" (or d "0ms")}}
   (when kicker [:p {:class "text-xs font-semibold uppercase tracking-[0.08em] text-brand-700"} kicker])
   [:h3 {:class "mt-2 text-xl font-semibold tracking-[-0.02em] text-zinc-900"} title]
   [:p {:class "mt-2 max-w-[40ch] text-[15px] leading-relaxed text-zinc-600"} line]
   (into [:div {:class "mt-6 flex-1"}] body)])

(defn- bento [signed-in?]
  [:section {:id "features" :class "container mx-auto px-6 py-20 lg:py-28" :aria-labelledby "features-h"}
   (m/section-head {:kicker "What greed does" :title [:span {:id "features-h"} "Tax first. Then where the rest goes."]
                  :line "Your payslip tells greed what SARS takes. Your bank statements show where the rest went. Every page opens on one clear card."})
   [:div {:class "mt-14 grid grid-cols-1 gap-5 lg:grid-cols-6"}
    (tile {:class "bg-gradient-to-br from-brand-50 to-white ring-brand-600/10 lg:col-span-4" :kicker "Tax"
           :title "See what SARS takes, and why"
           :line "Worked out from your payslip on the SARS 2026/27 tables: your PAYE, what your pension, medical aid and RA save you, and your tax for the year."}
          [:div {:class "grid grid-cols-1 gap-4 sm:grid-cols-2"}
           (m/shot {:label "From your November - 2026 payslip" :value "R4,096" :unit "to SARS a month"
                    :verdict {:text "14% of your income" :tone :neutral}
                    :stats [["Take-home" "R23,477"] ["Tax saved" "R585"] ["This year" "R49,152"]]})
           [:div {:class "rounded-lg bg-white p-5 shadow-card-md ring-1 ring-zinc-200/70"}
            [:p {:class "text-xs font-medium text-zinc-500"} "Your tax inputs"]
            [:ul {:class "mt-3 space-y-3"}
             (for [[t d] [["Your payslip" "Read, PAYE checked"] ["Your deductions" "Pension applied"] ["Your bank statements" "3 months read"]]]
               [:li {:class "flex items-start gap-2.5"}
                [:span {:class "mt-0.5 flex h-5 w-5 flex-shrink-0 items-center justify-center rounded-full bg-brand-50 text-brand-700 ring-1 ring-brand-600/20"} (svgs/check {:class "h-3 w-3"})]
                [:span [:span {:class "block text-sm font-semibold text-zinc-900"} t]
                 [:span {:class "block text-xs text-zinc-500"} d]]])]]])
    (tile {:class "bg-brand-950 ring-white/10 lg:col-span-2" :d "80ms"
           :kicker [:span {:class "text-brand-300"} "Payslip"]
           :title [:span {:class "text-white"} "Upload it. greed reads it."]
           :line [:span {:class "text-brand-100/70"} "PaySpace and most other payslips, read in seconds and never kept. Change a figure and greed marks it as edited."]}
          [:div {:class "space-y-2"}
           (for [[l v edited?] [["Gross pay" "R30,000" false] ["Pension fund" "R2,250" false] ["Net pay" "R23,477" true]]]
             [:div {:class "flex items-center justify-between gap-3 rounded-lg bg-white/5 px-3 py-2 ring-1 ring-white/10"}
              [:span {:class "text-sm text-brand-100/80"} l]
              [:span {:class "flex items-center gap-2"}
               [:span {:class (str "rounded-full px-2 py-0.5 text-[11px] font-medium "
                                   (if edited? "bg-amber-400/15 text-amber-200" "bg-brand-400/15 text-brand-200"))}
                (if edited? "Edited" "From payslip")]
               [:span {:class "text-sm font-semibold tabular-nums text-white"} v]]])])
    (tile {:class "bg-white ring-zinc-200/70 lg:col-span-3" :kicker "Statements" :d "0ms"
           :title "See where the rest went"
           :line "Upload a bank statement and greed sorts every payment, sets transfers aside, and checks the month against your budget."}
          (hero/bars {:title "Where it went"
                      :rows [{:label "Groceries" :value "R4,180" :amount 4180 :cls "bg-brand-600"}
                             {:label "Transport" :value "R2,240" :amount 2240 :cls "bg-brand-500"}
                             {:label "Bank fees" :value "R245" :amount 245 :cls "bg-zinc-400"}]}))
    (tile {:class "bg-white ring-zinc-200/70 lg:col-span-3" :kicker "Your tax return" :d "80ms"
           :title "Refund or owing, before you file"
           :line "Simulate your ITR12 with medical aid credits, RA contributions and travel allowances, and see the filing deadline that applies to you."}
          (m/shot {:label "Your 2025/26 return" :value "R3,240" :unit "refund"
                   :verdict {:text "Due back to you" :tone :good}
                   :stats [["Tax due" "R52,600"] ["PAYE paid" "R55,840"] ["File by" "22 Jan"]]}))]
   [:p {:class "enter mt-8 text-center text-sm text-zinc-500"}
    "Plus a budget, goals, a calendar and monthly insights, all fed by your payslip and statements."]])

;; ---------------------------------------------------------------------------
;; How it works

(defn- how []
  [:section {:id "how" :class "bg-zinc-50 py-20 lg:py-28" :aria-labelledby "how-h"}
   [:div {:class "container mx-auto px-6"}
    (m/section-head {:kicker "How it works" :title [:span {:id "how-h"} "From payslip to plan in three steps."] :center? true})
    [:ol {:class "relative mt-16 grid grid-cols-1 gap-10 md:grid-cols-3 md:gap-6"}
     [:div {:aria-hidden "true" :class "absolute left-[16%] right-[16%] top-7 hidden h-px bg-gradient-to-r from-brand-200 via-brand-400 to-brand-200 md:block"}]
     (for [[i icon t l] [[1 (svgs/document-text) "Upload your payslip" "Drop in your payslip PDF. greed reads your pay, PAYE and deductions, and checks the tax."]
                         [2 (svgs/banknotes) "Add a bank statement" "A PDF from FNB or Standard Bank. greed reads every line, then keeps only the totals."]
                         [3 (svgs/percent-badge) "See your tax and what's left" "What SARS takes, what your deductions save, and where the rest of your money goes."]]]
       [:li {:class "enter relative text-center" :style {"--d" (str (* 90 (dec i)) "ms")}}
        [:span {:class "relative mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-white text-brand-700 shadow-card-md ring-1 ring-brand-600/15"}
         icon
         [:span {:class "absolute -right-2 -top-2 flex h-6 w-6 items-center justify-center rounded-full bg-brand-600 text-xs font-semibold text-white"} i]]
        [:h3 {:class "mt-6 text-lg font-semibold tracking-[-0.01em] text-zinc-900"} t]
        [:p {:class "mx-auto mt-2 max-w-[32ch] text-[15px] leading-relaxed text-zinc-600"} l]])]]])

;; ---------------------------------------------------------------------------
;; The take-home calculator, live

(defn- calculator [cfg signed-in?]
  (let [{:keys [keep tax cents]} (monthly-take-home cfg sample-salary 30)]
    [:section {:id "keep" :aria-labelledby "keep-h" :class "container mx-auto px-6 py-20 lg:py-28"
               :data-tax (tax-config-json cfg)}
     [:div {:class "grid grid-cols-1 items-center gap-12 lg:grid-cols-2"}
      [:div
       (m/section-head {:kicker "Try it" :title "What do you actually take home?"
                      :line "Drag your salary. greed works it out on the SARS 2026/27 tables, the same ones the app uses."})
       [:a {:href (if signed-in? "/app/tax/income-tax-calculator" "/signup")
            :class "enter mt-8 inline-flex items-center gap-1.5 text-[15px] font-semibold text-brand-700 hover:text-brand-800"}
        "Open the full tax calculator" [:span {:aria-hidden "true"} "→"]]]
      [:div {:data-ui "" :class "enter relative overflow-hidden rounded-3xl bg-white p-6 shadow-[0_30px_60px_-30px_rgba(0,50,34,.35)] ring-1 ring-zinc-200/70 sm:p-8" :style {"--d" "80ms"}}
       [:div {:aria-hidden "true" :class "pointer-events-none absolute -right-20 -top-20 h-60 w-60 rounded-full bg-brand-100 blur-3xl"}]
       [:div {:class "relative"}
        [:p {:class "text-sm font-medium text-zinc-500"} "You keep, a month"]
        [:h2 {:id "keep-h" :class "mt-1 w-full font-semibold text-zinc-900 [font-size:var(--keep-fs,clamp(48px,6vw,80px))] leading-none tracking-[-0.045em]"}
         [:span {:class "sr-only"} "You keep "]
         [:span {:id "keep-out" :class "block whitespace-nowrap tabular-nums" :aria-live "polite"} (utilities/whole->rands keep)]]
        [:div {:class "mt-8"}
         [:label {:for "salary" :class "flex items-baseline justify-between gap-3"}
          [:span {:class "text-sm font-medium text-zinc-600"} "Monthly salary"]
          [:output {:id "salary-out" :for "salary" :class "text-lg font-semibold tabular-nums text-zinc-900"} (utilities/whole->rands sample-salary)]]
         [:input {:id "salary" :type "range" :min 5000 :max 200000 :step 500 :value sample-salary :class "salary-range mt-3 w-full"}]]
        [:div {:class "mt-6 grid grid-cols-2 gap-4"}
         [:div {:class "rounded-2xl bg-zinc-50 p-4 ring-1 ring-zinc-200/70"}
          [:p {:class "text-xs font-medium text-zinc-500"} "SARS takes"]
          [:p {:class "mt-1 text-xl font-semibold tabular-nums text-zinc-900"} [:span {:id "tax-out"} (utilities/whole->rands tax)]]
          [:p {:class "text-xs text-zinc-500"} "a month"]]
         [:div {:class "rounded-2xl bg-brand-50 p-4 ring-1 ring-brand-600/10"}
          [:p {:class "text-xs font-medium text-brand-700"} "Tax rate"]
          [:p {:class "mt-1 text-xl font-semibold tabular-nums text-brand-900"} [:span {:id "cents-out"} cents] "%"]
          [:p {:class "text-xs text-brand-700/80"} "of what you earn"]]]
        [:label {:class "mt-5 flex cursor-pointer items-center justify-between gap-3 rounded-2xl p-1"}
         [:span
          [:span {:class "block text-sm font-semibold text-zinc-900"} "65 or older"]
          [:span {:class "block text-xs text-zinc-500"} "Adds the secondary rebate"]]
         [:input {:id "older" :type "checkbox" :role "switch" :class "age-switch"}]]]]]]))

;; ---------------------------------------------------------------------------
;; Business

(defn- business [signed-in?]
  [:section {:id "business" :class "container mx-auto px-4 sm:px-6" :aria-labelledby "business-h"}
   [:div {:class "relative overflow-hidden rounded-[2rem] bg-brand-950 px-6 py-20 text-white sm:px-10 lg:px-14 lg:py-28"}
    [:div {:aria-hidden "true" :class "pointer-events-none absolute -left-40 -top-40 h-[34rem] w-[34rem] rounded-full bg-brand-500/25 blur-[120px]"}]
    [:div {:aria-hidden "true" :class "hero-grid pointer-events-none absolute inset-0 opacity-[0.06]"}]
    [:div {:class "relative"}
     (m/section-head {:kicker "For your business" :title [:span {:id "business-h"} "Your business, in the same account."] :dark? true
                    :line "Add a sole proprietorship, a (Pty) Ltd, a partnership, a trust or a non-profit. It gets its own company tax, VAT, statements and budget, and you switch to it in one click."})
     [:div {:class "mt-14 grid grid-cols-1 gap-5 lg:grid-cols-3"}
      (for [[d s] [["0ms" (m/shot {:label "VAT for Nov to Dec" :badge "Due 29 Jan" :value "R7,200" :unit "to pay"
                                   :verdict {:text "Due in 68 days" :tone :neutral}
                                   :bars {:title "VAT charged and VAT paid"
                                          :rows [{:label "On your sales" :value "R11,270" :amount 11270 :cls "bg-zinc-700"}
                                                 {:label "On your costs" :value "R4,070" :amount 4070 :cls "bg-brand-600"}]}})]
                   ["90ms" (m/shot {:label "Company tax, year to Feb 2027" :badge "Small business corporation" :value "R30,170" :unit "this year"
                                    :verdict {:text "Enough put away" :tone :good}
                                    :bars {:title "Where the profit goes" :of 420000
                                           :rows [{:label "The business keeps" :value "R389,830" :amount 389830 :cls "bg-brand-600"}
                                                  {:label "SARS" :value "R30,170" :amount 30170 :cls "bg-zinc-400"}]}})]
                   ["180ms" (m/shot {:label "Owner's pay" :value "R20,000" :unit "a month"
                                     :verdict {:text "On your personal Tax page" :tone :neutral}
                                     :bars {:title "Profit shares" :of 100
                                            :rows [{:label "You" :value "60%" :amount 60 :cls "bg-brand-600"}
                                                   {:label "Partner" :value "40%" :amount 40 :cls "bg-zinc-400"}]}})]]]
        [:div {:class "enter transition duration-300 hover:-translate-y-1" :style {"--d" d}} s])]
     [:ul {:class "enter mt-12 grid grid-cols-1 gap-6 sm:grid-cols-3"}
      (for [[t l] [["Tax on its Home" "Company tax, the next SARS date and VAT, first thing you see."]
                   ["SARS dates" "VAT201 and provisional tax worked out from the budget."]
                   ["Invite your team" "A partner or bookkeeper works under your plan."]]]
        [:li {:class "border-l border-white/15 pl-4"}
         [:p {:class "font-semibold text-white"} t]
         [:p {:class "mt-1 text-sm leading-relaxed text-brand-100/70"} l]])]
     [:div {:class "enter mt-12"}
      [:a {:href (if signed-in? "/app/choose?add=1#add-business" "/signup?as=business") :class m/btn-white}
       (if signed-in? "Add your business" "Start with your business") [:span {:aria-hidden "true"} "→"]]]]]])

;; ---------------------------------------------------------------------------
;; Plans

(defn- pricing
  "A summary of the plans; the full comparison lives on /pricing."
  [signed-in?]
  [:section {:id "plans" :class "container mx-auto px-6 py-16 lg:py-20" :aria-labelledby "plans-h"}
   [:div {:class "enter flex flex-col gap-8 rounded-3xl bg-zinc-50 p-8 ring-1 ring-zinc-200/70 sm:p-10 lg:flex-row lg:items-center lg:justify-between"}
    [:div
     [:p {:class m/eyebrow} "Pricing"]
     [:h2 {:id "plans-h" :class "mt-4 max-w-[20ch] text-[clamp(26px,2.8vw,36px)] font-semibold leading-tight tracking-[-0.03em] text-zinc-900"}
      "Start free. Upgrade when it pays for itself."]
     [:p {:class "mt-3 text-[15px] text-zinc-600"} (str (plans/trial-days) "-day trial of everything, no card needed. Cancel any time.")]]
    [:div {:class "flex flex-col gap-5 sm:flex-row sm:items-center"}
     [:dl {:class "flex gap-6"}
      (for [tier plans/tiers]
        [:div
         [:dt {:class "text-xs font-medium text-zinc-500"} (plans/tier-name tier)]
         [:dd {:class "mt-1 text-2xl font-semibold tracking-[-0.02em] tabular-nums text-zinc-900"}
          (first (plan-cards/price-line tier :monthly))
          (when-not (= :free tier) [:span {:class "text-sm font-medium text-zinc-500"} "/mo"])]])]
     [:a {:href "/pricing" :class m/btn-green} "Compare plans" [:span {:aria-hidden "true"} "→"]]]]])

;; ---------------------------------------------------------------------------
;; Close

(defn- closing [signed-in?]
  [:section {:class "container mx-auto px-4 pb-20 sm:px-6"}
   [:div {:class "relative overflow-hidden rounded-[2rem] bg-gradient-to-br from-brand-600 via-brand-700 to-brand-900 px-6 py-16 text-center text-white sm:px-10 lg:py-24"}
    [:div {:aria-hidden "true" :class "pointer-events-none absolute left-1/2 top-0 h-80 w-[40rem] -translate-x-1/2 rounded-full bg-brand-300/30 blur-[100px]"}]
    [:div {:class "relative"}
     [:h2 {:class "enter mx-auto max-w-[18ch] [text-wrap:balance] font-semibold text-white [font-size:clamp(34px,4.6vw,64px)] leading-[1.02] tracking-[-0.04em]"}
      "Your tax, worked out from your payslip."]
     [:p {:class "enter mx-auto mt-5 max-w-[46ch] text-lg text-white/85" :style {"--d" "60ms"}}
      "Join greed free. Upload your payslip and see what SARS takes in minutes."]
     [:div {:class "enter mt-9 flex flex-wrap justify-center gap-3" :style {"--d" "120ms"}}
      (if signed-in?
        [:a {:href "/app/tax" :class m/btn-white} "See your tax" [:span {:aria-hidden "true"} "→"]]
        [:a {:href "/signup" :class m/btn-white} "Create your free account" [:span {:aria-hidden "true"} "→"]])
      [:a {:href "/pricing" :class m/btn-glass} "See pricing"]]]]])

;; ---------------------------------------------------------------------------
;; Page-local style and behaviour

(def ^:private page-css
  "
.hero-grid{background-image:linear-gradient(rgba(255,255,255,.9) 1px,transparent 1px),linear-gradient(90deg,rgba(255,255,255,.9) 1px,transparent 1px);background-size:48px 48px;-webkit-mask-image:radial-gradient(ellipse at 70% 30%,#000 20%,transparent 70%);mask-image:radial-gradient(ellipse at 70% 30%,#000 20%,transparent 70%)}
.float{animation:float 7s ease-in-out infinite}
.float-slow{animation:float 9s ease-in-out infinite reverse}
@keyframes float{0%,100%{transform:translateY(0)}50%{transform:translateY(-10px)}}
.salary-range{accent-color:#0F6B4F;height:28px}
.age-switch{appearance:none;-webkit-appearance:none;flex-shrink:0;width:44px;height:26px;border-radius:999px;background:#d4d4d8;position:relative;cursor:pointer;transition:background-color .2s ease-out}
.age-switch::after{content:'';position:absolute;top:3px;left:3px;width:20px;height:20px;border-radius:999px;background:#fff;transition:transform .2s cubic-bezier(.16,1,.3,1)}
.age-switch:checked{background:#0F6B4F}
.age-switch:checked::after{transform:translateX(18px)}
.age-switch:focus-visible{outline:2px solid #18181b;outline-offset:2px}
#keep-out.tick{animation:keep-tick .35s cubic-bezier(.16,1,.3,1)}
@keyframes keep-tick{from{opacity:.4;transform:translateY(6px)}to{opacity:1;transform:none}}
html.js .enter{opacity:0;transform:translateY(24px);transition:opacity .8s cubic-bezier(.16,1,.3,1) var(--d,0ms),transform .8s cubic-bezier(.16,1,.3,1) var(--d,0ms)}
html.js .enter.in{opacity:1;transform:none}
html.js .enter:not(.in) .greed-bar-grow{animation:none;transform:scaleX(0)}
@media (prefers-reduced-motion:reduce){
  html.js .enter{opacity:1;transform:none;transition:none}
  html.js .enter:not(.in) .greed-bar-grow{transform:none}
  .float,.float-slow,#keep-out.tick{animation:none}
}
")

(def ^:private page-js
  "
(function(){
  var root=document.documentElement; root.classList.add('js');
  var reduce=window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  function rands(n){return 'R'+Math.round(n).toLocaleString('en-US');}

  // Entrances: each part rises once as it arrives; its bars grow then.
  var io=new IntersectionObserver(function(es){es.forEach(function(e){if(e.isIntersecting){e.target.classList.add('in');io.unobserve(e.target);}});},{rootMargin:'0px 0px -8% 0px'});
  document.querySelectorAll('.enter').forEach(function(el){io.observe(el);});
  setTimeout(function(){document.querySelectorAll('.enter').forEach(function(el){el.classList.add('in');});},2500);

  // The take-home calculator, on the server's own SARS tables.
  var box=document.getElementById('keep');
  var cfg=JSON.parse(box.getAttribute('data-tax'));
  var salary=document.getElementById('salary'), older=document.getElementById('older');
  var keepOut=document.getElementById('keep-out'), salOut=document.getElementById('salary-out');
  var taxOut=document.getElementById('tax-out'), centsOut=document.getElementById('cents-out');
  function annualTax(a,old){
    var b=null; cfg.brackets.forEach(function(x){if(a>=x[0]) b=x;});
    var g=b?b[2]+(a-b[0])*b[1]:0;
    return Math.max(0,g-cfg.primary-(old?cfg.secondary:0));
  }
  var h=document.getElementById('keep-h');
  function fit(){
    h.style.removeProperty('--keep-fs');
    var w=h.clientWidth, need=keepOut.scrollWidth;
    if(need>w){var fs=parseFloat(getComputedStyle(h).fontSize); h.style.setProperty('--keep-fs', Math.floor(fs*w/need)+'px');}
  }
  function update(){
    var m=+salary.value, t=annualTax(m*12,older.checked)/12;
    salOut.textContent=rands(m); taxOut.textContent=rands(t);
    centsOut.textContent=Math.round(t/m*100);
    var k=rands(m-t);
    if(keepOut.textContent!==k){keepOut.textContent=k; if(!reduce){keepOut.classList.remove('tick'); void keepOut.offsetWidth; keepOut.classList.add('tick');}}
    fit();
  }
  window.addEventListener('resize', fit); fit();
  salary.addEventListener('input',update); older.addEventListener('change',update);
})();
")

;; ---------------------------------------------------------------------------

(defn page [{:keys [session]}]
  (let [signed-in? (some? (:uid session))
        cfg (c/get-tax-config)]
    [:div {:class "bg-white"}
     [:style (biff/unsafe page-css)]
     (hero-section signed-in?)
     (trust)
     (bento signed-in?)
     (how)
     (calculator cfg signed-in?)
     (business signed-in?)
     (pricing signed-in?)
     (closing signed-in?)
     [:script (biff/unsafe page-js)]]))
