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
        "Logout" (shell "loginctl terminate-session 1") ;; works on my machine lol
        "Reboot" (shell "systemctl reboot")
        "Shutdown" (shell "systemctl poweroff")))))


