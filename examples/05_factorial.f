(func fact (n)
  (cond (lesseq n 1)
    1
    (times n
      (fact (minus n 1)))))

(print (fact 5))
