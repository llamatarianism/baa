(ns bitwarden
  (:require [babashka.fs :as fs]))

(def cache-file (str (or (System/getenv "XDG_RUNTIME_DIR") "/tmp") "/bw-fuzzel-cache"))
