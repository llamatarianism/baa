(ns utils 
  (:require [babashka.process :refer [shell]]
            [clojure.string :as str]))

(defn reset []
  (shell {:continue true} "pkill -x fuzzel")
  (shell {:continue true} "pkill -x nsxiv"))

(defn some-out [res]
  (some-> res :out str/trim not-empty))

;; input is a vector of strings.
(defn menu [input & {:keys [prompt width lines password?]
                     :or   {prompt "> " width 40 lines 15 password? false}}]
  (some-out (shell {:in (str/join "\n" input) :out :string :continue true} "fuzzel --dmenu" 
                     (str "-p " prompt)
                     (str "-w " width)
                     (str "-l " lines)
                     (if password? "--password=·" ""))))

(defn notify [head body]
  (shell "notify-send" head body)
  nil)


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
(ns bitwarden
  (:require utils
            [babashka.fs :as fs]
            [babashka.process :refer [shell]]
            [cheshire.core :as json]))

(def cache-file (str (System/getenv "XDG_RUNTIME_DIR") "/bw-fuzzel-cache"))

(defn prompt-master-pass []
  (utils/reset)
  (not-empty (utils/menu [] :prompt "  " :lines 0 :password? true)))

(defn get-key-from-vault [pass]
  (utils/some-out (shell {:out :string :extra-env {"BW_PASSWORD" pass} :continue true}
                         "bw unlock --raw --passwordenv BW_PASSWORD")))

(defn store-key [key]
  (println "Storing key in keyring.")
  (shell {:in key}
         "secret-tool store"
         "--collection=/org/freedesktop/secrets/collection/session"
         "--label=Bitwarden Session Key"
         "bitwarden"
         "sessionkey"))

(defn unlock-vault! []
  (when-let [pass (prompt-master-pass)]
    (if-let [key (get-key-from-vault pass)]
      (doto key store-key)
      (utils/notify "Bitwarden" "Failed to unlock vault."))))

(defn get-key-from-store []
  (utils/some-out (shell {:out :string :continue true} "secret-tool lookup bitwarden sessionkey")))

(defn get-names [key path]
  (if (fs/exists? path)
    (do (println "Reading names from cache.") (fs/read-all-lines path))
    (let [res (shell {:out :string :in nil :extra-env {"BW_SESSION" key}} "bw list items --nointeraction")
          xf (comp (filter #(= 1 (get % "type"))) (map #(get % "name")))
          names (->> res :out json/parse-string (into [] xf))]
      (println "Writing names to cache.")
      (fs/write-lines path names)
      names)))

(defn get-pass-with-choice [key names]
  (when-let [choice (not-empty (utils/menu names :prompt "  " :width 70))]
    (if-let [site-pass (utils/some-out (shell {:out :string :extra-env {"BW_SESSION" key} :continue true}
                                              "bw get password" choice))]
      (do (shell {:in site-pass} "wl-copy --paste-once")
          (utils/notify "Bitwarden" "Copied password to clipboard."))
      (utils/notify "Bitwarden" "Failed to retrieve password."))))

(defn run []
  (when-let [key (or (get-key-from-store) (unlock-vault!))]
    (get-pass-with-choice key (get-names key cache-file))))
(ns power
  (:require utils [babashka.process :refer [shell]]))

(defn you-sure? [choice]
  (let [res (utils/menu ["Yes" "No"] {:prompt (str choice "?  ")
                                      :lines 2})]
    (= res "Yes")))

(defn power-menu []
  (let [res (utils/menu ["Lock" "Logout" "Reboot" "Shutdown"]
                            {:prompt "󰐥  " :lines 4})]
    (when (and (seq res) (you-sure? res))
      (case res
        "Lock" (shell "swaylock")
        "Logout" (shell "loginctl terminate-session self") ;; TODO FIX. `shell` runs in its own session so this does not work. 
        "Reboot" (shell "systemctl reboot")
        "Shutdown" (shell "systemctl poweroff")))))


(ns launcher
  (:require [utils :as utils]
            [babashka.process :refer [shell]]))

(defn launch []
  (utils/reset)
  (shell "fuzzel" "-p   " "-w 40"))
(ns weather 
  (:require [cheshire.core :as json]
            [babashka.http-client :as http]
            [clojure.string :as str]))


(def icons [" " " " "󰖐 " "󰖐 " "" " " " " "󰖔 " " " " " "󰼶 " "󰼶 " "󰙿 " "" "" "󰖓 "
            " " " " "󰼶 " "󰼶 " "󰙿 " "" "" "󰖓 " " " " " "󰼶 " "󰼶 ""󰙿 " "" "" "󰖓 "" " " "
            "󰼶 " "󰼶 " "󰙿 " "" ""  "󰖓 "])

(def phase-map {"New Moon" ""     
                "Waxing Crescent" ""
                "First Quarter" ""
                "Waxing Gibbous" ""
                "Full Moon" ""
                "Waning Gibbous" ""
                "Last Quarter" ""
                "Waning Crescent" ""})



(defn get-temp [w] (get-in w ["current_condition" 0 "temp_C"]))

(defn get-icon [w]
  (let [url (get-in w ["current_condition" 0 "weatherIconUrl" 0 "value"])
        icon_num (-> url (str/split #"_") (get 3))]
    (get icons (dec (parse-long icon_num)))))

(defn get-phase [w]
  (let [phase (get-in w ["weather" 0 "astronomy" 0 "moon_phase"])]
    (get phase-map phase)))

(defn get-weather [] (json/parse-string (:body (http/get "https://wttr.in/?format=j2"))))

(defn format-weather []
  (let [[icon temp phase] ((juxt get-icon get-temp get-phase) (get-weather))]
    (print (json/generate-string {"text" (str icon temp "°C")
                                  "alt" (str "MOON: " phase)}))))
(ns wallpaper
  (:require [babashka.process :refer [shell process]]
            [babashka.fs :as fs] 
            [clojure.string :as str]
            utils))

(def wall-dir (str (fs/home) "/Pictures/Wallpapers"))

(defn extract-pids [proc]
  (->> proc :out str/split-lines (remove str/blank?) not-empty))

(defn prompt-wall []
  (utils/reset)
  (-> (shell {:out :string :continue true} "nsxiv -to" wall-dir) 
      :out str/trim not-empty))

(defn rand-wall []
  (-> wall-dir fs/list-dir rand-nth fs/unixify))

(defn set-wall [path]
  (when (not-empty path) 
    (let [pids (extract-pids (shell {:out :string :continue true} "pgrep swaybg"))]
      (process ["swaybg" "-i" path "-m" "fill"] {:continue true :err :discard})
      (when pids
        (Thread/sleep 1000)
        (doseq [pid pids] (shell {:continue true} "kill" pid))))))

(ns main
  (:require wallpaper weather launcher power bitwarden volume))

(defn -main [opt & _]
  (println opt)
  (case opt
    "wall" (wallpaper/set-wall (wallpaper/prompt-wall))
    "randwall" (wallpaper/set-wall (wallpaper/rand-wall))
    "weather" (weather/format-weather)
    "launch" (launcher/launch)
    "power" (power/power-menu)
    "password" (bitwarden/run)
    "upvol" (volume/change-vol (volume/get-vol) 5)
    "downvol" (volume/change-vol (volume/get-vol) -5)))
(ns user (:require [main])) (apply main/-main *command-line-args*)