(ns bitwarden
  (:require utils
            [babashka.fs :as fs]
            [babashka.process :refer [shell]]
            [cheshire.core :as json]))

(def cache-file (str (or (System/getenv "XDG_RUNTIME_DIR") "/tmp") "/bw-fuzzel-cache"))

(defn prompt-master-pass []
  (utils/reset)
  (utils/menu [] :prompt " > " :lines 0 :password? true))

(defn get-key-from-vault [pass]
  (:out (shell {:out :string :extra-env {"BW_PASSWORD" pass} :continue true}
               "bw unlock --raw --passwordenv BW_PASSWORD")))

(defn store-key [key]
  (shell {:in key}
         "secret-tool store"
         "--collection=/org/freedesktop/secrets/collection/session"
         "--label='Bitwarden Session Key'"
         "bitwarden"
         "sessionkey"))

(defn unlock-vault! []
  (let [key (get-key-from-vault (prompt-master-pass))]
    (store-key key)
    key))

(defn get-key-from-store []
  (:out (shell {:out :string :continue true} "secret-tool lookup bitwarden sessionkey")))

(defn get-names [key path]
  (if (fs/exists? path)
    (fs/read-all-lines path)
    (let [res (shell {:out :string :in nil :extra-env {"BW_SESSION" key}} "bw list items --nointeraction")
          xf (comp (filter #(= 1 (get % "type"))) (map #(get % "name")))
          names (->> res :out json/parse-string (into [] xf))]
      (fs/write-lines path names)
      names)))

(defn get-pass-with-choice [key names]
  (let [choice (utils/menu names :prompt " > " :width 70)
        site-pass (:out
                    (shell {:out :string :extra-env {"BW_SESSION" key} :continue true}
                           "bw get password" choice))]
    (if (seq site-pass)
      (do (shell {:in site-pass} "wl-copy")
          (utils/notify "Bitwarden" "Copied password to clipboard."))
      (utils/notify "Bitwarden" "Failed to retrieve password."))))

(defn run []
  (let [key (or (get-key-from-store) (unlock-vault!)) 
        names (get-names key cache-file)]
    (get-pass-with-choice key names)))
