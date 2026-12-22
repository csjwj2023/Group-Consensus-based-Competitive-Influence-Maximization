package group;

import influence.IntArraySet;
import influence.Sampler;
import influence.Vertex;
import it.unimi.dsi.fastutil.ints.IntArrayList;

import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

public class OPIMForBMC {
	
	public static CountDownLatch latch;
	public static int state;
	public static volatile int R;
	
	public static IntArraySet calSeed(Sampler sampler, double epsilon, double delta, int N0, int mode,
									  int Nmax, Vertex[] Node, double budget, double[] cost, double minCost, int threadNum) {
		int numOfNodes = Node.length;
		state = 0;
		latch = new CountDownLatch(threadNum);
		R = N0;
		List<Vertex[]> RRSet = new ArrayList<Vertex[]>(16 * R);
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
		threads[0] = new OPIMForBMC.SampleThread(sampler, ite, RRSet, firstCoved, covCount[0], seed, setIndex);
		for(int i = 1; i < threadNum; i++) {
			threads[i] = new OPIMForBMC.SampleThread(sampler.clone(), ite, RRSet, firstCoved, covCount[i], seed, setIndex);
		}
		for(Thread t:threads) {
			t.start();
		}

		try {
			latch.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}
		double coverage1 = 0;
		int i_max = (int) Math.round(Math.log((double) Nmax / N0) /  Math.log(2));
		double delta1 = delta / i_max / 3, delta2 = delta / i_max / 3;
		double oL, oU;
		double approx = 1 - (1)/Math.pow(Math.E, 0.5) - epsilon;
		if(mode == 0) {
			coverage1 = BudgetMaxCov.getMaxCoverage(RRSet, Node, budget, seed, cost, firstCoved, setIndex, minCost, delta1);
		} else if(mode == 1) {
			coverage1 = BudgetMaxCov.getMaxCovWithUpBound(RRSet, Node, budget, seed, cost, firstCoved, setIndex, minCost, delta1);
		} else if(mode == 2) {
			coverage1 = BudgetMaxCov.getMaxCovOfSPBA(RRSet, Node, budget, seed, cost, firstCoved, setIndex, minCost, delta1);
		} else {
			throw new IllegalArgumentException("NO THIS MODE!");
		}
		for(int i = 1; i <= i_max && R < Nmax; i++) {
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
			for(int j = 0; j < threadNum; j++) {
				coverage2 += covCount[j][0];
				covCount[j][0] = 0;
			}
			oL = lwBound(coverage2, delta2) * numOfNodes / R;
			oU = upBound(coverage1, delta1) * numOfNodes / R;
			if(oL / oU >= approx){
				fina(threads);
				return seed;
			}
			if(mode == 0) {
				coverage1 = BudgetMaxCov.getMaxCoverage(RRSet, Node, budget, seed, cost, firstCoved, setIndex, minCost, delta1);
			} else if(mode == 1) {
				coverage1 = BudgetMaxCov.getMaxCovWithUpBound(RRSet, Node, budget, seed, cost, firstCoved, setIndex, minCost, delta1);
			} else {
				coverage1 = BudgetMaxCov.getMaxCovOfSPBA(RRSet, Node, budget, seed, cost, firstCoved, setIndex, minCost, delta1);
			}
			R = RRSet.size();
		}
		fina(threads);
		return seed;
	}

	public static double upBound(double cov1, double delta1) {
		double ee = 1 - 1 / Math.pow(Math.E, 0.5);
		double lnDelta = - Math.log(delta1);
        return Math.pow(Math.pow(cov1 / ee + lnDelta / 2, 0.5) + Math.pow( lnDelta / 2, 0.5), 2);
	}

	public static double lwBound(int cov2, double delta2) {
		double lnDelta = - Math.log(delta2);
		return (Math.pow(Math.pow(cov2 + 2 * lnDelta / 9, 0.5) - Math.pow( lnDelta / 2, 0.5), 2) - lnDelta / 18);
	}
	
	public static void fina(Thread[] threads) {
		state = 1;
		for(Thread t:threads) {
			LockSupport.unpark(t);
		}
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
			while(OPIMForBMC.state == 0) {
				int R = OPIMForBMC.R;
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
				CountDownLatch latch = OPIMForBMC.latch;
				latch.countDown();
				LockSupport.park();
			}
		}

	}
}


