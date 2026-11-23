(func bubble (xs n)
  (cond (less n 2)
    xs
    (cond (greater (head xs) (head (tail xs)))
      (cons (head (tail xs))
        (bubble
          (cons (head xs) (tail (tail xs)))
          (minus n 1)))
      (cons (head xs)
        (bubble (tail xs) (minus n 1))))))

(func bubbleSort (xs n passes)
  (cond (equal passes 0)
    xs
    (bubbleSort (bubble xs n) n
                (minus passes 1))))

(print (bubbleSort '(4 1 3 2) 4 3))
