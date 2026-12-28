(ns bitwarden
  (:require utils
            [babashka.fs :as fs]
            [babashka.process :refer [shell]]
            [cheshire.core :as json]))

(def cache-file (str (or (System/getenv "XDG_RUNTIME_DIR") "/tmp") "/bw-fuzzel-cache"))

(defn get-password []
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

(defn get-key-from-store []
  (:out (shell {:out :string} "secret-tool lookup bitwarden sessionkey")))

(defn get-names [path key]
  (if (fs/exists? path)
    (fs/read-all-lines path)
    (let [res (shell {:out :string :in nil :extra-env {"BW_SESSION" key}} "bw list items --nointeraction")
          data (-> res :out json/parse-string)]
      (for [entry data
            :when (= 1 (get entry "type"))]
        (get entry "name")
      ))))

