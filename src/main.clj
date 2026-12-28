(ns main
  (:require wallpaper weather launcher power))

(defn -main [opt & _]
  (println opt)
  (case opt
    "wall" (wallpaper/set-wall (wallpaper/prompt-wall))
    "randwall" (wallpaper/set-wall (wallpaper/rand-wall))
    "weather" (weather/format-weather)
    "launch" (launcher/launch)
    "power" (power/power-menu)
   :else 0)) 
