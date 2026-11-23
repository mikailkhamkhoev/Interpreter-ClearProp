(setq x 19)
(setq expression '(plus x 23))
(print
  (prog (x)
    (setq x 7)
    (eval expression)))
(print (eval expression))
