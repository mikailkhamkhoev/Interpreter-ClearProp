(func sumList (xs n)
  (cond (equal n 0)
    0
    (plus (head xs)
      (sumList (tail xs)
               (minus n 1)))))

(print (sumList '(4 1 9 2) 4))
