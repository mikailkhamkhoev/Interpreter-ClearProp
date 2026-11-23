(func reverseList (xs n acc)
  (cond (equal n 0)
    acc
    (reverseList (tail xs)
      (minus n 1)
      (cons (head xs) acc))))

(print
  (reverseList '(1 2 3 4) 4 ()))
