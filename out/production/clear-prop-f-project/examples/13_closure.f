(func makeAdder (start)
  (prog (n f)
    (setq n start)
    (setq f (lambda (x) (plus n x)))
    (setq n (plus n 5))
    f))

(setq addTen (makeAdder 5))
(print (addTen 3))
