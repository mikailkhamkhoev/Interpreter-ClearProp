(func mapList (f xs n)
  (cond (equal n 0)
    xs
    (cons (f (head xs))
      (mapList f (tail xs) (minus n 1)))))

(print (mapList (lambda (x) (times x x))
                '(1 2 3) 3))
(print (mapList isint '(1 2.0 3) 3))
