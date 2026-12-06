(ns com.greed.ui.app.calendar
  "The Calendar of the current profile: Personal's events and payday, or a
   business's events with its SARS due dates added automatically."
  (:require [com.biffweb :as biff]
            [com.greed.ui :as ui]
            [com.greed.data.core :as data]
            [com.greed.ui.components.headers :as headers]
            [com.greed.ui.components.calendars :as calendars]
            [com.greed.ui.components.stats :as stats]
            [com.greed.utilities.due-dates :as due-dates]
            [com.greed.ui.components.hero :as hero])
  (:import [java.time LocalDate]))

(defn- current-month-year []
  (let [now (LocalDate/now)]
    [(.getMonthValue now) (.getYear now)]))

(defn- payday
  "Personal's payday; a business has none."
  [{:keys [session] :as ctx}]
  (when-not (data/session-business ctx)
    (:finances/payday (data/get-finances ctx (:uid session)))))

(defn events
  "The profile's events, by date. A business's include its SARS due dates
   from the start of this month to a year ahead."
  [ctx]
  (let [business (data/session-business ctx)
        stored   (data/get-events ctx (data/owner ctx))
        today    (LocalDate/now)]
    (if business
      (sort-by #(or (:event/date %) "")
               (concat stored (due-dates/sars-events business (.withDayOfMonth today 1) (.plusYears today 1))))
      stored)))

(defn- business-hero
  "A business has no payday: its hero leads with the next SARS date, then
   what it is, the next bill, and any overdue to-dos."
  [events]
  (let [today  (LocalDate/now)
        dated  (keep #(when-let [d (:event/date %)] (assoc % ::date (LocalDate/parse d))) events)
        ahead  (sort-by ::date (remove #(or (:event/done %) (.isBefore ^LocalDate (::date %) today)) dated))
        sars   (first (filter :event/auto ahead))
        d      (::date sars)
        days   (when d (.between java.time.temporal.ChronoUnit/DAYS today d))
        short  #(.format ^LocalDate % (java.time.format.DateTimeFormatter/ofPattern "d MMM"))
        next-bill (first (filter #(and (= :bill (:event/type %)) (not (:event/auto %))) ahead))
        overdue (count (filter #(and (= :todo (:event/type %)) (not (:event/done %)) (.isBefore ^LocalDate (::date %) today)) dated))]
    (hero/card
     {:label "Next SARS date"
      :badge (when d (hero/badge (short d)))
      :verdict (cond (nil? d) nil
                     (<= days 7) {:text (if (zero? days) "Due today" (str "Due in " days " day" (when (not= 1 days) "s"))) :tone :bad}
                     (<= days 21) {:text (str "Due in " days " days") :tone :warn}
                     :else {:text "Nothing due soon" :tone :good})
      :value (cond (nil? d) "-" (zero? days) "Today" :else (str days))
      :unit (cond (nil? d) "no SARS dates yet" (zero? days) "is due" :else (str "day" (when (not= 1 days) "s") " to go"))
      :stats [["What's due" (if sars (:event/title sars) "Set up VAT or a year end in Settings")]
              ["Next bill" (if next-bill (str (:event/title next-bill) " · " (short (::date next-bill))) "None coming")]
              ["Overdue to-dos" (str overdue) (if (pos? overdue) "text-rose-600" "text-zinc-400")]]})))

(defn page [ctx]
  (let [pd     (payday ctx)
        events (events ctx)
        [month year] (current-month-year)]
    (ui/app
     ctx
     [:div {:class "space-y-7"}
      (headers/pages-heading ["Calendar"]
                             (if-let [b (data/session-business ctx)]
                               (str (:business/name b) "'s dates. SARS due dates are added for you.")
                               "Your paydays, bills and to-dos."))
      (if (data/session-business ctx)
        (business-hero events)
        (stats/calendar-hero pd events))
      [:div {:class "grid grid-cols-1 gap-4 lg:grid-cols-3 lg:items-start"
             ;; Lives here rather than on the nav buttons: those are inside
             ;; #calendar-grid and die with each swap, so they could never
             ;; hear their own afterRequest to un-dim. Bubbled events from
             ;; whichever button fired keep this wrapper alive.
             :_ "on htmx:beforeRequest from #calendar-grid add .opacity-50 to #calendar-grid
on htmx:afterRequest remove .opacity-50 from #calendar-grid"}
       [:div {:class "lg:col-span-2"} (calendars/calendar year month pd events)]
       [:div {:class "lg:col-span-1 space-y-4"}
        (calendars/todos-panel ctx events)
        (calendars/scheduled-panel ctx events)]]])))

(defn calendar-grid [{:keys [params] :as ctx}]
  (let [month (Integer/parseInt (:month params))
        year  (Integer/parseInt (:year params))]
    (calendars/calendar year month (payday ctx) (events ctx))))

(def ^:private hx-refresh {:status 200 :headers {"HX-Refresh" "true"} :body ""})

(defn create-event [{:keys [params] :as ctx}]
  (data/create-event ctx)
  (let [events (events (biff/assoc-db ctx))]
    (if (empty? (:type params))
      (calendars/todos-panel ctx events)
      (calendars/scheduled-panel ctx events))))

(defn toggle-event [ctx]
  (data/toggle-event ctx)
  (calendars/todos-panel ctx (events (biff/assoc-db ctx))))

(defn delete-event [ctx]
  (data/delete-event ctx)
  hx-refresh)
