package group;

import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

import influence.IntArraySet;
import influence.Sampler;
import influence.Vertex;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;

public class DSSAForBMC {
	
	public static CountDownLatch latch;
	public static int state;
	public static volatile int R;
	
	public static IntArraySet calSeed(Sampler sampler, double epsilon, double delta,
			int Nmax, Vertex[] Node, double budget, double[] cost, double minCost, int threadNum) {
		state = 0;
		int numOfNodes = Node.length;
		latch = new CountDownLatch(threadNum);
		R = (int) Math.round(2 * (Math.E - 2) * Math.pow(1 + epsilon, 2) * Math.log(2 / delta) / Math.pow(epsilon, 2));
		List<Vertex[]> RRSet = new ArrayList<Vertex[]>();

		IntArraySet seed = new IntArraySet(numOfNodes);

		List<IntArrayList> setIndex = new ArrayList<>();
		for(int i=0; i<numOfNodes; i++) {
			setIndex.add(new IntArrayList());
		}
		// Multithreading
		final AtomicInteger ite = new AtomicInteger(0);
		Thread[] threads = new Thread[threadNum];
		int[] firstCoved = new int[numOfNodes];
		int[][] covCount = new int[threadNum][1];
		threads[0] = new SampleThread(sampler, ite, RRSet, firstCoved, covCount[0], seed, setIndex);
		for(int i = 1; i < threadNum; i++) {
			threads[i] = new SampleThread(sampler.clone(), ite, RRSet, firstCoved, covCount[i], seed, setIndex);
		}
		for(Thread t:threads) {
			t.start();
		}

		try {
			latch.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}
		double coverage1 = BudgetMaxCov.getOpt(RRSet, Node,
				budget, seed, cost, firstCoved, setIndex, minCost);
		do {
			ite.set(0);
			latch = new CountDownLatch(threadNum);
			for(Thread t:threads) {
				LockSupport.unpark(t);
			}
			try {
				latch.await();
			} catch (InterruptedException e) {
				e.printStackTrace();
			}
			int coverage2 = 0;
			for(int i = 0; i < threadNum; i++) {
				coverage2 += covCount[i][0];
				covCount[i][0] = 0;
			}
			double epsilon1 = coverage1 /coverage2 - 1;
			if(epsilon1 <= epsilon) {
				double epsilon2 = (epsilon - epsilon1) / (2 * (1 + epsilon1));
				double epsilon3 = (epsilon - epsilon1) / (2 * (1 - 1 / Math.sqrt(Math.E)));
				double temp = (double) 2 * (Math.E - 2) * (1 + epsilon2);
				double delta1 = Math.exp(-coverage1 * Math.pow(epsilon3, 2) / (temp * (1 + epsilon1)));
				double delta2 = Math.exp(-(coverage2 - 1) * Math.pow(epsilon2, 2) / temp);
				if(delta1 + delta2 <= delta) {
					fina(threads);
					return seed;
				}
			}
			coverage1 = BudgetMaxCov.getOpt(RRSet, Node, budget, seed, cost, firstCoved, setIndex, minCost);
			R = RRSet.size();
			
		} while(coverage1 < Nmax && R < 300000000);
		fina(threads);
		return seed;
	}
	
	public static void fina(Thread[] threads) {
		state = 1;
		for(Thread t:threads) {
			LockSupport.unpark(t);
		}
	}
	
	public static double calCov(Sampler sampler, double epsilon, double delta,
								Vertex[] Node, double budget, double[] cost, IntOpenHashSet Seed, int threads) {
		Queue<Double> tmpCost = new PriorityQueue<>();
		for(double c:cost) {
			tmpCost.offer(c);
		}
		double tmpB = budget;
		while(!tmpCost.isEmpty()) {
			double c = tmpCost.poll();
			if(c <= tmpB) {
				tmpB -= c;
			}
		}
		double t0 = 3 * Math.log(2 / delta);
		double tt = t0 / Math.pow(epsilon, 2);
		if(tt > 21e8) tt = 21e8;
        final double Nmax = tt;
		AtomicInteger ite = new AtomicInteger(0);
		AtomicInteger coverage = new AtomicInteger(0);
		final int R = (int) 21e8;
		final CountDownLatch latch = new CountDownLatch(threads);
		for(int i = 1; i <= threads; i++) {
			Thread thread = new Thread(()->{
				Sampler sample = sampler.clone();
				while(ite.getAndIncrement() < R && coverage.get() < Nmax) {
					Vertex[] s = sample.Sample();
					for(Vertex v:s) {
						if(Seed.contains(v.id)) {
							coverage.getAndIncrement();
							break;
						}
					}
				}
				latch.countDown();
			}, "Thread"+i);
			thread.start();
		}
		try {
			latch.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}
		return (double)coverage.get() / (ite.get() - threads) * Node.length;
	}

	static class SampleThread extends Thread {
		Sampler sampler;
		AtomicInteger ite;
		final List<Vertex[]> RRSet;
		int[] firstCov;
		int[] count;
		IntArraySet Seed;
		List<IntArrayList> setIndex;

		public SampleThread(Sampler sampler, AtomicInteger ite, List<Vertex[]> RRSet, int[] firstCov, int[] count,
							IntArraySet seed, List<IntArrayList> setIndex) {
			this.sampler = sampler;
			this.ite = ite;
			this.RRSet = RRSet;
			this.firstCov = firstCov;
			this.count = count;
			this.Seed = seed;
			this.setIndex = setIndex;
		}

		@Override
		public void run() {
			while(DSSAForBMC.state == 0) {
				int R = DSSAForBMC.R;
				int i;
				while(ite.getAndIncrement() < R) {
					Vertex[] rs = sampler.Sample();
					synchronized (RRSet) {
						i = RRSet.size();
						RRSet.add(rs);
					}
					for(Vertex v:rs) {
						synchronized (v) {
							firstCov[v.id] += 1;
							setIndex.get(v.id).add(i);
						}
					}
					for(Vertex v:rs) {
						if(Seed.contains(v.id)) {
							count[0]++;
							break;
						}
					}
				}
				CountDownLatch latch = DSSAForBMC.latch;
				latch.countDown();
				LockSupport.park();
			}
		}

	}

}
