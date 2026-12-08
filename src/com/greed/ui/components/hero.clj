(ns com.greed.ui.components.hero
  "The header card at the top of every tab, kept simple: a small label
   (with an optional badge), one big figure with its unit, a short status,
   and three key numbers. Nothing else: the breakdowns and bars live in the
   page's sections below. The card is white with a faint brand wash, so it
   stands out without shouting.

   `bars` stays here for the page sections and the Home page, which use it
   on their own.")

(def panel-class "relative overflow-hidden rounded-lg bg-white ring-1 ring-zinc-200/70")

(defn badge
  "A short fact for the label row, e.g. a payday or a tax year, shown as
   plain text after the label (\"Left over in your plan · Payday 25 Nov\").
   Not a pill: a hero has one pill, its status."
  [text & {:keys [tone]}]
  [:span {:class (str "text-sm font-medium "
                      (case tone
                        :brand "text-brand-700"
                        :rose  "text-rose-700"
                        "text-zinc-700"))}
   text])

(defn- pct [part whole]
  (if (and whole (pos? whole)) (min 100.0 (max 0.0 (* 100.0 (/ (double part) whole)))) 0.0))

;; ---------------------------------------------------------------------------
;; Pictures

(defn bars
  "The card's picture: one row per amount [{:label :value (text) :amount
   :cls}], scaled to `of` (the whole, for shares) or else to the largest.
   A short `note` may follow."
  [{:keys [title rows of note]}]
  (let [top (or of (apply max 1 (map :amount rows)))]
    [:div {:class "rounded-md bg-zinc-50 p-5 ring-1 ring-zinc-200/50"}
     (when title [:p {:class "text-xs font-medium text-zinc-500"} title])
     [:div {:class (str (when title "mt-3 ") "space-y-3")}
      (for [{:keys [label value amount cls]} rows]
        [:div {:class "text-sm"}
         [:div {:class "flex items-baseline justify-between gap-3"}
          [:span {:class "truncate text-zinc-600"} label]
          [:span {:class "flex-shrink-0 font-semibold tabular-nums text-zinc-900"} value]]
         [:span {:class "mt-1.5 block h-2 overflow-hidden rounded-full bg-zinc-200/70"}
          [:span {:class (str "block h-full rounded-full greed-bar-grow " (or cls "bg-brand-600"))
                  :style {:width (str (if (pos? (or amount 0)) (max 2.0 (pct amount top)) 0) "%")}}]]])]
     (when note [:p {:class "mt-3 text-xs text-zinc-500"} note])]))

;; ---------------------------------------------------------------------------
;; Plain words: one name for each idea, the same on every page and for both
;; profiles, and a one-line explanation for the few terms that must stay.

(def tips
  "What a term means, in a sentence. Shown by `tip` as a small (i)."
  {:money-in        "Everything that came into your account: salary, payments from clients, refunds. Money moved from your own other accounts is left out."
   :money-out       "Everything that left your account, apart from money moved to your own other accounts."
   :spent-vs-last   "This month's money out on your bank statements, against last month's. Up is more spent."
   :left-over       "Money in minus money out: what you still have from the month."
   :planned         "What your budget says you will spend in the month."
   :not-in-budget   "Money out that didn't match a budget item by its reference: everyday spending like groceries, fuel and eating out."
   :in-budget       "Payments on the statement that match a budget item by its reference, such as a debit order. They are checked against that item, not counted twice."
   :own-accounts    "Money moved between your own accounts, such as to savings. It is not spending, so it is left out of money in and out."
   :deductions      "Pension, provident fund, an RA and medical aid on your payslip lower the tax taken each month. Add them under Salary and deductions on Budget."
   :tax-per-rand    "The share of what you earn in the year that goes to SARS, after rebates and deductions. 26% means 26c of every R1."
   :top-rate        "The rate on your next rand of income. Only the part of your income inside the top bracket is taxed at this rate, not all of it."
   :saved           "The share of what comes in that your budget puts away as savings. 7% means 7c of every R1. 20% is a strong goal."
   :pay-period      "The days from one payday to the next. The daily amount is what is left over, spread over the days until payday."
   :bank-fees       "What the bank charged you, from the fee lines on your statements."
   :set-aside       "Money the business puts away each month for SARS, VAT and reserves, so it is ready when payments are due."
   :vat-to-pay      "VAT charged on sales, minus VAT paid on costs. This is what goes to SARS on the VAT201 for the period."
   :vat-period      "The two months each VAT return covers. Category A periods end in odd months, B in even months; C is monthly."
   :provisional-tax "A company pays its income tax in advance, in two payments during its financial year and a top-up after it ends."
   :profit-tax      "The share of taxable profit that goes to SARS. 21% means 21c of every R1 of profit."
   :sbc             "A small business corporation pays less company tax on its first R550,000 or so of taxable income, on SARS's sliding scale. Above that it is the normal 27%."
   :taxable-income  "Income minus the costs SARS lets you deduct. Tax is worked out on this amount."})

(defn tip
  "A small (i) after a label that opens the plain meaning of `term` (a key of
   `tips`), in a popover above the page. No script needed."
  [term]
  (when-let [text (tips term)]
    (let [id (str "tip-" (name term) "-" (subs (str (random-uuid)) 0 8))]
      [:<>
       [:button {:type "button" :popovertarget id :aria-label "What does this mean?"
                 :class "ml-1 inline-flex h-4 w-4 items-center justify-center rounded-full align-[-2px] text-[10px] font-semibold text-zinc-400 ring-1 ring-zinc-300 transition-colors hover:text-zinc-900 hover:ring-zinc-500 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-zinc-500"}
        "i"]
       [:div {:id id :popover "auto" :role "tooltip"
              :class "m-auto w-[min(88vw,22rem)] rounded-lg bg-zinc-900 p-4 text-left text-sm font-normal leading-relaxed text-white shadow-card-md backdrop:bg-black/10"}
        text]])))

(defn verdict
  "The card's verdict: a short coloured status that says at a glance whether
   the number is good. `tone` is :good, :warn, :bad or :neutral."
  [{:keys [text tone]}]
  (when text
    [:span {:class (str "inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold ring-1 "
                        (case tone
                          :good "bg-brand-50 text-brand-800 ring-brand-600/20"
                          :warn "bg-amber-50 text-amber-800 ring-amber-600/20"
                          :bad  "bg-rose-50 text-rose-700 ring-rose-600/20"
                          "bg-zinc-100 text-zinc-700 ring-zinc-200"))}
     [:span {:aria-hidden "true"
             :class (str "h-1.5 w-1.5 rounded-full "
                         (case tone :good "bg-brand-600" :warn "bg-amber-500" :bad "bg-rose-600" "bg-zinc-400"))}]
     text]))

;; ---------------------------------------------------------------------------
;; The card

(defn stat
  "One supporting figure: [label value], [label value value-class] or
   [label value value-class tip-term]."
  [[label value cls term]]
  ;; a row (label left, figure right) on a phone, a column from sm up
  [:div {:class "flex min-w-0 items-baseline justify-between gap-3 py-2.5 sm:block sm:py-0"}
   [:p {:class "min-w-0 text-sm font-medium text-zinc-500 sm:text-xs"} label (when term (tip term))]
   [:p {:class (str "flex-shrink-0 text-sm font-semibold tabular-nums sm:mt-1 sm:truncate sm:text-lg " (or cls "text-zinc-900"))} value]])

(defn- shell
  "The surface every hero sits on: white, with a faint brand wash."
  [& body]
  (into
   [:section {:class "relative overflow-hidden rounded-xl bg-gradient-to-br from-brand-50/70 via-white to-white ring-1 ring-zinc-200/70"}]
   body))

(defn card
  "The header card. Options:
     :label   the small label             :badge  a pill beside it
     :value   the headline figure         :unit   its muted unit
     :tone    :rose for a warning         :footer anything after (a link, say)
     :verdict {:text :tone} a short status, e.g. {:text \"R760 under plan\" :tone :good}
     :stats   three [label value cls tip-term]
   :reading and :picture are accepted but not shown: the hero keeps to one
   figure, its status and three numbers."
  [{:keys [label badge value unit tone stats footer] verdict-map :verdict}]
  (shell
   [:div {:class "px-5 py-5 sm:px-8 sm:py-7"}
    ;; the label (and its fact) on the left; on desktop the status pill in
    ;; the top right corner, on a phone under the figure
    [:div {:class "flex items-start justify-between gap-4"}
     [:p {:class "flex min-w-0 flex-wrap items-baseline gap-x-2 gap-y-0.5 text-sm font-medium text-zinc-500"}
      [:span label]
      (when badge (list [:span {:aria-hidden "true" :class "hidden text-zinc-300 sm:inline"} "·"] badge))]
     (when verdict-map [:div {:class "hidden flex-shrink-0 sm:block"} (verdict verdict-map)])]
    [:p {:class "mt-4 flex flex-wrap items-baseline gap-x-2.5 gap-y-1"}
     [:span {:class (str "text-4xl font-semibold leading-none tracking-[-0.035em] tabular-nums sm:text-5xl "
                         (if (= :rose tone) "text-rose-700" "text-zinc-900"))}
      value]
     (when unit [:span {:class "text-sm font-medium text-zinc-500"} unit])]
    (when verdict-map [:div {:class "mt-3 sm:hidden"} (verdict verdict-map)])
    (when (seq stats)
      [:div {:class "mt-5 grid grid-cols-1 divide-y divide-zinc-100 border-t border-zinc-200/60 sm:mt-6 sm:grid-cols-3 sm:gap-4 sm:divide-y-0 sm:pt-5"}
       (map stat (take 3 stats))])
    footer]))

(defn empty-card
  "The card when there is nothing to show yet: what it will show, and the
   way in. `actions` are [text href] pairs; the first is the main one."
  [{:keys [label title body actions]}]
  (shell
   [:div {:class "px-6 py-7 sm:px-8 sm:py-8"}
    (when label [:p {:class "text-sm font-medium text-zinc-500"} label])
    [:p {:class "mt-3 max-w-[32ch] text-2xl font-semibold tracking-[-0.025em] text-zinc-900"} title]
    (when body [:p {:class "mt-2 max-w-[60ch] text-sm leading-relaxed text-zinc-600"} body])
    (when (seq actions)
      [:div {:class "mt-5 flex flex-wrap gap-3"}
       (for [[i [text href]] (map-indexed vector actions)]
         [:a {:href href
              :class (str "inline-flex items-center gap-1.5 rounded-md px-4 py-2 text-sm font-semibold transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-zinc-400 "
                          (if (zero? i)
                            "bg-zinc-900 text-white hover:bg-zinc-800"
                            "bg-white text-zinc-900 ring-1 ring-zinc-200 hover:bg-zinc-50"))}
          text])])]))
