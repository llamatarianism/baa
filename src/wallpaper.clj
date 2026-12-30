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
  (utils/some-out (shell {:out :string :continue true} "nsxiv -to" wall-dir)))

(defn rand-wall []
  (-> wall-dir fs/list-dir rand-nth fs/unixify))

(defn set-wall [path]
  (when path
    (let [pids (extract-pids (shell {:out :string :continue true} "pgrep swaybg"))]
      (process ["swaybg" "-i" path "-m" "fill"] {:continue true :err :discard})
      (when pids
        (Thread/sleep 1000)
        (doseq [pid pids] (shell {:continue true} "kill" pid))))))

