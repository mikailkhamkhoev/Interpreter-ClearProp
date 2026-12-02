(func square (n)
  (return (times n n)))
(setq n 0)
(print
  (while (less n 10)
    (cond (greatereq (square n) 20)
      (break)
      (setq n (plus n 1)))))
(print n)
