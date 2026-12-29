package com.javastudy.stage04.lock;

import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 【本节目标】
 * 1. 掌握 ReentrantLock 的基本姿势：lock() 之后必须在 finally 里 unlock()。
 * 2. 会用 tryLock()（不阻塞）和 lockInterruptibly()（可被中断的等锁）。
 * 3. 理解公平锁与非公平锁的取舍。
 * 4. 用 Condition 手写一个有界队列，实现生产者-消费者，并保证程序能正常退出。
 *
 * 【阅读顺序】
 * basicLock() -> reentrant() -> tryLockDemo() -> interruptibleLock() -> fairness() -> conditionQueue()
 *
 * 【观察点】
 * - basicLock 的结果与期望值完全一致（4 线程 × 2 万次 = 8 万）。
 * - interruptibleLock 中，卡在 lockInterruptibly() 的线程收到 interrupt 后抛 InterruptedException，
 *   并没有拿到锁，也不会继续往下执行。
 * - conditionQueue 里队列容量只有 3，生产快、消费慢，所以 producer 会在 put() 里阻塞等待。
 *
 * 与前端的心智差异：
 * JS 的 async 函数里没有“锁”这个概念，共享状态靠“只有一个线程在跑 + 微任务顺序”来保证安全。
 * Java 里多条线程真并发，synchronized 是 JVM 内置锁（隐式加锁/释放），
 * ReentrantLock 是显式锁，能力更强（可中断、可超时、可分条件队列），但必须自己 unlock，
 * 忘了 unlock 就等于把锁永久泄漏，后续线程全部卡死。
 */
public final class ReentrantLockDemo {

    private static final int THREADS = 4;
    private static final int LOOPS = 20_000;

    private ReentrantLockDemo() {
    }

    public static void run() {
        basicLock();
        reentrant();
        tryLockDemo();
        interruptibleLock();
        fairness();
        conditionQueue();
    }

    // ------------------------------------------------------------------
    // 1. 基本用法：lock / unlock 必须成对，unlock 放在 finally
    // ------------------------------------------------------------------
    private static void basicLock() {
        System.out.println("-- 1. ReentrantLock 基本用法：4 线程各自增 2 万次 --");
        Counter counter = new Counter();
        Thread[] threads = new Thread[THREADS];
        for (int i = 0; i < THREADS; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < LOOPS; j++) {
                    counter.increment();
                }
            }, "lock-worker-" + (i + 1));
        }
        for (Thread thread : threads) {
            thread.start();
        }
        for (Thread thread : threads) {
            joinQuietly(thread, 10_000);
        }
        System.out.println("  结果 = " + counter.value() + "，期望 = " + (THREADS * LOOPS)
                + "（一致说明加锁正确）");
        System.out.println("  坑：如果 unlock 不写在 finally 里，临界区抛异常就会永久占着锁，其他线程全部卡死。");
    }

    // ------------------------------------------------------------------
    // 2. 可重入：同一个线程可以重复获取同一把锁
    // ------------------------------------------------------------------
    private static void reentrant() {
        System.out.println("-- 2. 可重入：同一线程重复 lock 不会把自己锁死 --");
        ReentrantLock lock = new ReentrantLock();
        lock.lock();
        try {
            System.out.println("  第一次 lock，holdCount = " + lock.getHoldCount());
            lock.lock();
            try {
                System.out.println("  第二次 lock，holdCount = " + lock.getHoldCount());
            } finally {
                lock.unlock();
            }
            System.out.println("  释放一次后，holdCount = " + lock.getHoldCount());
        } finally {
            lock.unlock();
        }
        System.out.println("  最后 isLocked = " + lock.isLocked() + "（锁必须解锁同样次数才会真正释放）");
    }

    // ------------------------------------------------------------------
    // 3. tryLock：不等待，拿不到立刻返回 false
    // ------------------------------------------------------------------
    private static void tryLockDemo() {
        System.out.println("-- 3. tryLock：尝试获取，拿不到就返回 false，不会阻塞 --");
        ReentrantLock lock = new ReentrantLock();
        lock.lock(); // 主线程先占住锁
        try {
            Thread worker = new Thread(() -> {
                boolean got = lock.tryLock();
                System.out.println("  [trylock-worker] tryLock() 结果 = " + got + "（不等待，立即返回）");
                if (got) {
                    try {
                        System.out.println("  不应该走到这里");
                    } finally {
                        lock.unlock();
                    }
                }
                boolean gotWithWait = false;
                try {
                    gotWithWait = lock.tryLock(100, java.util.concurrent.TimeUnit.MILLISECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                System.out.println("  [trylock-worker] tryLock(100ms) 结果 = " + gotWithWait + "（等 100ms 仍拿不到）");
            }, "trylock-worker");
            worker.start();
            joinQuietly(worker, 3000);
        } finally {
            lock.unlock();
        }
    }

    // ------------------------------------------------------------------
    // 4. 可中断锁：等锁的过程中可以被 interrupt 打断
    // ------------------------------------------------------------------
    private static void interruptibleLock() {
        System.out.println("-- 4. lockInterruptibly：等锁时可以被中断，避免无限等待 --");
        ReentrantLock lock = new ReentrantLock();
        lock.lock();
        try {
            Thread worker = new Thread(() -> {
                try {
                    System.out.println("  [interruptible-worker] 尝试 lockInterruptibly()，此时锁被主线程持有");
                    lock.lockInterruptibly();
                    try {
                        System.out.println("  不应该走到这里（主线程还没释放锁）");
                    } finally {
                        lock.unlock();
                    }
                } catch (InterruptedException e) {
                    System.out.println("  [interruptible-worker] 等锁时被中断，放弃获取锁并退出");
                    Thread.currentThread().interrupt();
                }
            }, "interruptible-worker");
            worker.start();
            sleepQuietly(150);
            worker.interrupt();
            joinQuietly(worker, 3000);
        } finally {
            lock.unlock();
        }
        System.out.println("  synchronized 做不到这一点：synchronized 等锁不可中断，只能一直等到拿到锁。");
    }

    // ------------------------------------------------------------------
    // 5. 公平锁
    // ------------------------------------------------------------------
    private static void fairness() {
        System.out.println("-- 5. 公平锁 vs 非公平锁 --");
        ReentrantLock fair = new ReentrantLock(true);
        ReentrantLock unfair = new ReentrantLock();
        System.out.println("  new ReentrantLock(true).isFair()  = " + fair.isFair() + "（按等待顺序排队，吞吐较低）");
        System.out.println("  new ReentrantLock().isFair()      = " + unfair.isFair() + "（允许插队，吞吐更高，默认）");
        System.out.println("  选择：绝大多数场景用非公平锁；对“饥饿”敏感（如任务调度）再考虑公平锁。");
    }

    // ------------------------------------------------------------------
    // 6. Condition 实现有界队列（生产者-消费者）
    // ------------------------------------------------------------------
    private static void conditionQueue() {
        System.out.println("-- 6. Condition + ReentrantLock 实现有界队列（容量 3，生产 10 个 / 消费 10 个）--");
        BoundedQueue<String> queue = new BoundedQueue<>(3);

        Thread producer = new Thread(() -> {
            try {
                for (int i = 1; i <= 10; i++) {
                    queue.put("data-" + i);
                    System.out.println("  [producer] 生产 data-" + i + "，队列大小 = " + queue.size());
                    Thread.sleep(20);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "producer");

        Thread consumer = new Thread(() -> {
            try {
                for (int i = 1; i <= 10; i++) {
                    String item = queue.take();
                    System.out.println("  [consumer] 消费 " + item + "，队列大小 = " + queue.size());
                    Thread.sleep(80); // 消费比生产慢，队列会满，producer 会被阻塞
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "consumer");

        producer.start();
        consumer.start();
        joinQuietly(producer, 10_000);
        joinQuietly(consumer, 10_000);
        System.out.println("  生产/消费结束，队列最终大小 = " + queue.size());
        System.out.println("  Condition 的价值：notFull / notEmpty 两个等待队列互不干扰，");
        System.out.println("  比 wait/notifyAll（所有等待者一起醒来再抢锁）更精确、唤醒成本更低。");
    }

    // ------------------------------------------------------------------
    // 被测代码
    // ------------------------------------------------------------------
    private static final class Counter {

        private final ReentrantLock lock = new ReentrantLock();
        private int count;

        void increment() {
            lock.lock();
            try {
                count++;
            } finally {
                lock.unlock();
            }
        }

        int value() {
            lock.lock();
            try {
                return count;
            } finally {
                lock.unlock();
            }
        }
    }

    /**
     * 有界队列：数组 + 头尾指针 + 两个 Condition。
     * 关键点：await() 必须写在 while 循环里——被唤醒不代表条件一定成立（可能是别的线程抢先消费了）。
     */
    private static final class BoundedQueue<T> {

        private final Object[] items;
        private final ReentrantLock lock = new ReentrantLock();
        private final Condition notFull = lock.newCondition();
        private final Condition notEmpty = lock.newCondition();
        private int head;
        private int tail;
        private int size;

        BoundedQueue(int capacity) {
            this.items = new Object[capacity];
        }

        void put(T item) throws InterruptedException {
            lock.lock();
            try {
                while (size == items.length) {
                    notFull.await(); // 队列满：释放锁并挂起，等消费者腾出位置
                }
                items[tail] = item;
                tail = (tail + 1) % items.length;
                size++;
                notEmpty.signalAll(); // 通知等待取数据的线程
            } finally {
                lock.unlock();
            }
        }

        @SuppressWarnings("unchecked")
        T take() throws InterruptedException {
            lock.lock();
            try {
                while (size == 0) {
                    notEmpty.await(); // 队列空：等生产者放数据
                }
                T item = (T) items[head];
                items[head] = null; // 帮助 GC，避免队列里残留引用
                head = (head + 1) % items.length;
                size--;
                notFull.signalAll();
                return item;
            } finally {
                lock.unlock();
            }
        }

        int size() {
            lock.lock();
            try {
                return size;
            } finally {
                lock.unlock();
            }
        }
    }

    // ------------------------------------------------------------------
    // 小工具
    // ------------------------------------------------------------------
    private static void joinQuietly(Thread thread, long millis) {
        try {
            thread.join(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        if (thread.isAlive()) {
            System.out.println("  警告：线程 " + thread.getName() + " 在 " + millis + "ms 内没有结束");
        }
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
