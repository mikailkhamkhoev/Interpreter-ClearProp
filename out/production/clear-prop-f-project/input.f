// 01_arithmetic.f
(print (minus (times (plus 2 3) 4) 6))

// 02_types_and_logic.f
(print (divide 5 2))
(print (divide 5 2.0))
(print (and (isreal 2.5)
            (not (equal 4 5))))

// 03_list_operations.f
(print (cons (head '(10 20 30))
             (tail '(0 40 50))))
(print (isnull ()))
(print (islist ()))

// 04_prog_scope.f
(setq x 7)
(print
  (prog (x y)
    (setq x 1)
    (setq y 2)
    (plus x y)))
(print x)

// 05_factorial.f
(func fact (n)
  (cond (lesseq n 1)
    1
    (times n
      (fact (minus n 1)))))

(print (fact 5))

// 06_fibonacci.f
(func fib (n)
  (cond (less n 2)
    n
    (plus (fib (minus n 1))
          (fib (minus n 2)))))

(print (fib 10))

// 07_gcd.f
(func gcd (a b)
  (cond (equal a b)
    a
    (cond (greater a b)
      (gcd (minus a b) b)
      (gcd a (minus b a)))))

(print (gcd 48 18))

// 08_loop.f
(func square (n)
  (return (times n n)))
(setq n 0)
(print
  (while (less n 10)
    (cond (greatereq (square n) 20)
      (break)
      (setq n (plus n 1)))))
(print n)

// 09_sum_list.f
(func sumList (xs n)
  (cond (equal n 0)
    0
    (plus (head xs)
      (sumList (tail xs)
               (minus n 1)))))

(print (sumList '(4 1 9 2) 4))

// 10_reverse_list.f
(func reverseList (xs n acc)
  (cond (equal n 0)
    acc
    (reverseList (tail xs)
      (minus n 1)
      (cons (head xs) acc))))

(print
  (reverseList '(1 2 3 4) 4 ()))

// 11_bubble_sort.f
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

// 12_map_lambda.f
(func mapList (f xs n)
  (cond (equal n 0)
    xs
    (cons (f (head xs))
      (mapList f (tail xs) (minus n 1)))))

(print (mapList (lambda (x) (times x x))
                '(1 2 3) 3))
(print (mapList isint '(1 2.0 3) 3))

// 13_closure.f
(func makeAdder (start)
  (prog (n f)
    (setq n start)
    (setq f (lambda (x) (plus n x)))
    (setq n (plus n 5))
    f))

(setq addTen (makeAdder 5))
(print (addTen 3))

// 14_insertion_sort.f
(func insert (x xs n)
  (cond (equal n 0)
    (cons x xs)
    (cond (lesseq x (head xs))
      (cons x xs)
      (cons (head xs)
            (insert x (tail xs) (minus n 1))))))
(func sortList (xs n)
  (cond (equal n 0)
    xs
    (insert (head xs)
            (sortList (tail xs) (minus n 1))
            (minus n 1))))
(print (sortList '(4 1 3 2) 4))

// 15_eval.f
(setq x 19)
(setq expression '(plus x 23))
(print
  (prog (x)
    (setq x 7)
    (eval expression)))
(print (eval expression))
