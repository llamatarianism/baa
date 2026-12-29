(ns volume
  (:require utils 
            [babashka.fs :as fs]
            [babashka.process :refer [shell]]))

(def socket (str (System/getenv "XDG_RUNTIME_DIR") "/wob.sock"))

(defn get-vol []
  (let [res (shell {:out :string} "pactl get-sink-volume @DEFAULT_SINK@")
        [_ vol-str] (re-find #"(\d+)%" (:out res))]
    (parse-long vol-str)))

(defn set-vol [n]
  (shell "pactl set-sink-volume @DEFAULT_SINK@" (str n "%")))

(defn change-vol [old change]
  (let [new (min 100 (max 0 (+ old change)))]
    (set-vol new)
    (fs/spit socket (str new "\n"))))
