(setq x 7)
(print
  (prog (x y)
    (setq x 1)
    (setq y 2)
    (plus x y)))
(print x)
