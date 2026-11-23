(func gcd (a b)
  (cond (equal a b)
    a
    (cond (greater a b)
      (gcd (minus a b) b)
      (gcd a (minus b a)))))

(print (gcd 48 18))
