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


