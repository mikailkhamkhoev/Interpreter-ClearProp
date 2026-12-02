(func fib (n)
  (cond (less n 2)
    n
    (plus (fib (minus n 1))
          (fib (minus n 2)))))

(print (fib 10))
