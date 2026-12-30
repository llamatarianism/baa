(ns volume
  (:require utils 
            [babashka.fs :as fs]
            [babashka.process :refer [shell]]))

(def socket (str (System/getenv "XDG_RUNTIME_DIR") "/wob.sock"))

(defn get-vol []
  (let [res (shell {:out :string} "wpctl get-volume @DEFAULT_AUDIO_SINK@")]
    (->> res :out (re-find #"\d\.\d\d") parse-double (* 100) Math/round)))

(defn change-vol! [sign]
  (shell "wpctl set-volume -l 1.0 @DEFAULT_AUDIO_SINK@" (str "5%" sign))
  (fs/spit socket (str (get-vol) "\n")))
