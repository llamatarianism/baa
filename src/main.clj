(ns main
  (:require wallpaper weather launcher power bitwarden volume))

(defn -main [opt & _]
  (case opt
    "wall" (wallpaper/set-wall (wallpaper/prompt-wall))
    "randwall" (wallpaper/set-wall (wallpaper/rand-wall))
    "weather" (weather/format-weather)
    "launch" (launcher/launch)
    "power" (power/power-menu)
    "password" (bitwarden/run)
    "upvol" (volume/change-vol! "+")
    "downvol" (volume/change-vol! "-")
    :else (System/exit 1)))
