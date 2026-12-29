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
