package influence;

import group.RandomWeightedSample;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import source.Clustering;
import source.Network;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public class ApproSimulateMulit {
	int [] groupOfNode; // group id of Node[index]
	int [] firstNeighborIndex;
	int [] neighbor;
	int [][] nodesPerGroup; // nodes id of each group
	int [][] Active; // initial active node state
	static final int PACTIVE = 1;
	static final int NACTIVE = -1;
	static final int INACTIVE = 0;
	static Random r = new Random();
	int[] CNode; // competitors
	int[][] PNode; // seed set
	Vertex [] Node; // source node list
	Vertex [] Group; // sup node list of groups
	double[] lam;
	double Delta;
	static final double e = Math.E;

	RandomWeightedSample rws;
	int[][] inf4Simulate;
	double[] sigma4Simulate;
	double[] spreadSum;
	double[] NspreadSum;
	double epsilon;
	int maxSteps = 256;

	public ApproSimulateMulit(Clustering clustering, Network network,
							  int[] CNode, int[][] PNode, double epsilon, double delta,
                              Vertex [] Node, Vertex [] Group, double[] lam){
		this.firstNeighborIndex = network.firstNeighborIndex;
		this.neighbor = network.neighbor;
		this.groupOfNode = clustering.getClusters();
		this.CNode = CNode;
		this.PNode = PNode;
		this.rws = RandomWeightedSample.getInstance();
		Active = new int[PNode.length][Node.length];
		spreadSum = new double[PNode.length];
		NspreadSum = new double[PNode.length];
		sigma4Simulate = new double[PNode.length];
		for (int i = 0; i < PNode.length; i++) {
			for(int v:CNode) {
				Active[i][v] = NACTIVE;
			}
			for(int v:this.PNode[i]) {
				Active[i][v] = PACTIVE;
			}
			spreadSum[i] = 0.0;
			NspreadSum[i] = 0.0;
			sigma4Simulate[i] = 0.0;
		}

		this.Node = Node;
		this.Group = Group;
		this.nodesPerGroup = clustering.getNodesPCluster();
		this.Delta = 0.01;
		this.epsilon = epsilon;
		if(lam == null) {
			lam = new double[Node.length];
			Arrays.fill(lam, 1.0);
		}
		this.lam = lam;
	}

	public double[] simulation(int numOfTimes, int threadNum) {
        Arrays.fill(spreadSum, 0.0);
		final CountDownLatch latch = getCountDownLatch(threadNum, numOfTimes);
		try {
			latch.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}

		for (int i = 0; i < spreadSum.length; i++) {
			spreadSum[i] = spreadSum[i] / numOfTimes;
		}

		return spreadSum;
	}

	public double[] simulationApr(int threadNum) {
		Arrays.fill(spreadSum, 0.0);
		int sets = spreadSum.length;
		int N = Node.length;
		final double ST = (double) N * 4 * (e - 2) * Math.log(8 / Delta) / 0.25;
		AtomicInteger[] ite = new AtomicInteger[sets];
		for (int i = 0; i < sets; i++) {
			ite[i] = new AtomicInteger(0);
		}
		final CountDownLatch latch0 = getCountDownLatchWithStopT(threadNum, ST, ite);
		try {
			latch0.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}
		double[] mu = new double[sets];
		int[] N2 = new int[sets];
		for (int i = 0; i < sets; i++) {
			mu[i] = spreadSum[i] / ite[i].getAndIncrement() / N;
			N2[i] = (int) ((double) 8 * (e - 2) * Math.log(4 / Delta) / epsilon / mu[i]);
		}

		Arrays.fill(spreadSum, 0.0);
		Arrays.fill(sigma4Simulate, 0.0);
		final CountDownLatch latch1 = getCountDownLatchWithSigma(threadNum, N2, true);
		try {
			latch1.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}
		double[] sigma = new double[sets];
		final int[] NN = new int[sets];
		for (int i = 0; i < sets; i++) {
			sigma[i] = sigma4Simulate[i] / N2[i] / N / N;
			double a = 2 * sigma[i] + epsilon * mu[i];
			double b = 2 * epsilon * mu[i];
			if(a > b) {
				NN[i] = (int) ((double) 9 * (e - 2) * Math.log(4 / Delta) * a / epsilon / epsilon / mu[i] / mu[i]);
			} else {
				NN[i] = (int) ((double) 9 * (e - 2) * Math.log(4 / Delta) * b / epsilon / epsilon / mu[i] / mu[i]);
			}
		}

		Arrays.fill(spreadSum, 0.0);
		final CountDownLatch latch = getCountDownLatchWithSigma(threadNum, NN, false);
		try {
			latch.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}

		for (int i = 0; i < sets; i++) {
			spreadSum[i] = spreadSum[i] / NN[i];
		}
		return spreadSum;
	}

	public TwoTuple<double[], Double> simulationAprWithNum(int threadNum) {
		double beginTime = System.currentTimeMillis();
		double endTime = System.currentTimeMillis();
		Arrays.fill(spreadSum, 0.0);
		beginTime = System.currentTimeMillis();
		int sets = spreadSum.length;
		final int[] NN = new int[sets];
		Arrays.fill(NN, 400);
		inf4Simulate = new int[sets][400];
		final CountDownLatch latch = getCountDownLatchMulti(threadNum, NN);
		try {
			latch.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}
		endTime = System.currentTimeMillis();
		double minInf = Node.length;
		int minIndex = 0;
		for (int i = 0; i < sets; i++) {
			spreadSum[i] = spreadSum[i] / NN[i];
			if (spreadSum[i] < minInf) {
				minInf = spreadSum[i];
				minIndex = i;
			}
			System.out.println(spreadSum[i]);
		}

		double t1 = endTime - beginTime;

		int N = Node.length;
		final double ST = (double) N * 4 * (e - 2) * Math.log(8 / Delta) / 0.25;
		int[] N1 = new int[sets];
		for (int i = 0; i < sets; i++) {
			N1[i] = (int) (ST / spreadSum[i]);
		}

		double[] mu = new double[sets];
		int[] N2 = new int[sets];
		for (int i = 0; i < sets; i++) {
			mu[i] = spreadSum[i] / N;
			N2[i] = (int) ((double) 8 * (e - 2) * Math.log(4 / Delta) / epsilon / mu[i]);
		}

		double[] sigma = new double[sets];
		final int[] N3 = new int[sets];
		double[] ites = new double[sets];
		for (int i = 0; i < sets; i++) {
			for (int inf:inf4Simulate[i]) {
				sigma[i] += Math.pow(inf-spreadSum[i], 2);
			}
			sigma[i] = sigma[i] / (NN[i]-1) / N / N;
			double a = 2 * sigma[i];
			double b = 2 * epsilon * mu[i];
			if(a > b) {
				N3[i] = (int) ((double) 9 * (e - 2) * Math.log(4 / Delta) * a / epsilon / epsilon / mu[i] / mu[i]);
			} else {
				N3[i] = (int) ((double) 9 * (e - 2) * Math.log(4 / Delta) * b / epsilon / epsilon / mu[i] / mu[i]);
			}
			ites[i] = N1[i] + 2*N2[i] + N3[i];
		}

		beginTime = System.currentTimeMillis();
		final int N0 = 200;
		final CountDownLatch latch0 = getCountDownLatchOne(threadNum, N0, minIndex);
		try {
			latch0.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}
		endTime = System.currentTimeMillis();

		double t2 = endTime - beginTime;

		double time = 0.0;
		System.out.println(minIndex);
		for (int i = 0; i < sets; i++) {
			System.out.println(ites[i]);
			if(minIndex != i) { // only for two seed sets.
				if(ites[i] >= ites[minIndex]) {
					time += t2 * (ites[i] - ites[minIndex]) / N0; // Single spread simulate time.
				}
				time += t1 * ites[i] / NN[i]; // Multi spread simulate time.
			}
		}

//		Arrays.sort(ites);
//		for (int i = 1; i < sets; i++) {
//			times += (double)(ites[i] - ites[i-1]) * (sets+1-i) / (sets+1);
//		}

		return new TwoTuple<>(ites, time);
	}

	private CountDownLatch getCountDownLatch(int threadNum, int NN) {
		final int L = Node.length;
		AtomicInteger ite = new AtomicInteger(0);
		final CountDownLatch latch = new CountDownLatch(threadNum);
		for(int i = 1; i <= threadNum; i++) {
			Thread thread = new Thread(()->{
				int [] PReverse = new int[L];
				int [] NReverse = new int[L];
				int [] GPReverse = new int[L];
				int [] GNReverse = new int[L];
				int [] state = new int[L];
				int [] ANodes = new int[L];
				int [] BNodes = new int[L];
				int [] AGroups = new int[Group.length];
				int [] BGroups = new int[Group.length];
				while(ite.getAndIncrement() < NN) {
					SimulateP(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups);
				}
				latch.countDown();
			}, "Thread-S"+i);
			thread.start();
		}
		return latch;
	}

	private CountDownLatch getCountDownLatchOne(int threadNum, int NN, int numOfP) {
		final int L = Node.length;
		AtomicInteger ite = new AtomicInteger(0);
		final CountDownLatch latch = new CountDownLatch(threadNum);
		for(int i = 1; i <= threadNum; i++) {
			Thread thread = new Thread(()->{
				int [] PReverse = new int[L];
				int [] NReverse = new int[L];
				int [] GPReverse = new int[L];
				int [] GNReverse = new int[L];
				int [] state = new int[L];
				int [] ANodes = new int[L];
				int [] BNodes = new int[L];
				int [] AGroups = new int[Group.length];
				int [] BGroups = new int[Group.length];
				while(ite.getAndIncrement() < NN) {
					SimulateOne(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups, numOfP);
				}
				latch.countDown();
			}, "Thread-S"+i);
			thread.start();
		}
		return latch;
	}

	private CountDownLatch getCountDownLatchWithStopT(int threadNum, double stopT, AtomicInteger[] ite) {
		final int L = Node.length;
		final CountDownLatch latch = new CountDownLatch(threadNum);
		for(int i = 1; i <= threadNum; i++) {
			Thread thread = new Thread(()->{
				int [] PReverse = new int[L];
				int [] NReverse = new int[L];
				int [] GPReverse = new int[L];
				int [] GNReverse = new int[L];
				int [] state = new int[L];
				int [] ANodes = new int[L];
				int [] BNodes = new int[L];
				int [] AGroups = new int[Group.length];
				int [] BGroups = new int[Group.length];
				boolean toStop;
				do {
					Arrays.fill(PReverse, -1);
					Arrays.fill(NReverse, -1);
					Arrays.fill(GPReverse, -1);
					Arrays.fill(GNReverse, -1);
					toStop = true;
					for (int j = 0; j < PNode.length; j++) {
						if(spreadSum[j] >= stopT) continue;
						SimulateOne(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups, j);
						ite[j].incrementAndGet();
						toStop = false;
					}
				} while (!toStop);
				latch.countDown();
			}, "Thread-S"+i);
			thread.start();
		}
		return latch;
	}

	private CountDownLatch getCountDownLatchWithSigma(int threadNum, int[] NN, boolean sigma) {
		final int L = Node.length;
		int maxN = 0;
		for (int n:NN) {
			maxN = Math.max(n, maxN);
		}
		AtomicInteger ite = new AtomicInteger(0);
		final CountDownLatch latch = new CountDownLatch(threadNum);
		for(int i = 1; i <= threadNum; i++) {
			int finalMaxN = maxN;
			Thread thread = new Thread(()->{
				int [] PReverse = new int[L];
				int [] NReverse = new int[L];
				int [] GPReverse = new int[L];
				int [] GNReverse = new int[L];
				int [] state = new int[L];
				int [] ANodes = new int[L];
				int [] BNodes = new int[L];
				int [] AGroups = new int[Group.length];
				int [] BGroups = new int[Group.length];
				if(sigma) {
					int[] count1 = new int[PNode.length];
					int[] count2 = new int[PNode.length];
					int index;
					while((index = ite.getAndIncrement()) < finalMaxN) {
						Arrays.fill(PReverse, -1);
						Arrays.fill(NReverse, -1);
						Arrays.fill(GPReverse, -1);
						Arrays.fill(GNReverse, -1);
						for (int j = 0; j < PNode.length; j++) {
							if (index >= NN[j]) continue;
							count1[j] = SimulateOne(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups, j);
						}
						Arrays.fill(PReverse, -1);
						Arrays.fill(NReverse, -1);
						Arrays.fill(GPReverse, -1);
						Arrays.fill(GNReverse, -1);
						for (int j = 0; j < PNode.length; j++) {
							if (index >= NN[j]) continue;
							count2[j] = SimulateOne(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups, j);
						}
						for (int j = 0; j < count1.length; j++) {
							if (index >= NN[j]) continue;
							double sig = Math.pow(count2[j] - count1[j], 2) / 2;
							synchronized (Node) {
								sigma4Simulate[j] += sig;
							}
						}
					}
				} else {
					int index;
					while((index = ite.getAndIncrement()) < finalMaxN) {
						Arrays.fill(PReverse, -1);
						Arrays.fill(NReverse, -1);
						Arrays.fill(GPReverse, -1);
						Arrays.fill(GNReverse, -1);
						for (int j = 0; j < PNode.length; j++) {
							if (index >= NN[j]) continue;
							SimulateOne(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups, j);
						}
					}
				}
				latch.countDown();
			}, "Thread-S"+i);
			thread.start();
		}
		return latch;
	}

	private CountDownLatch getCountDownLatchMulti(int threadNum, int[] NN) {
		final int L = Node.length;
		int maxN = 0;
		for (int n:NN) {
			maxN = Math.max(n, maxN);
		}
		AtomicInteger ite = new AtomicInteger(0);
		final CountDownLatch latch = new CountDownLatch(threadNum);
		for(int i = 1; i <= threadNum; i++) {
			int finalMaxN = maxN;
			Thread thread = new Thread(()->{
				int [] PReverse = new int[L];
				int [] NReverse = new int[L];
				int [] GPReverse = new int[L];
				int [] GNReverse = new int[L];
				int [] state = new int[L];
				int [] ANodes = new int[L];
				int [] BNodes = new int[L];
				int [] AGroups = new int[Group.length];
				int [] BGroups = new int[Group.length];
				int index;
				while((index = ite.getAndIncrement()) < finalMaxN) {
					Arrays.fill(PReverse, -1);
					Arrays.fill(NReverse, -1);
					Arrays.fill(GPReverse, -1);
					Arrays.fill(GNReverse, -1);
					Int2ObjectOpenHashMap<int[]> infNodeMapA = new Int2ObjectOpenHashMap<>();
					Int2ObjectOpenHashMap<int[]> infNodeMapB = new Int2ObjectOpenHashMap<>();
					if (index < NN[0]) {
						inf4Simulate[0][index] = SimulateOne1(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups, 0, infNodeMapA, infNodeMapB);
					}
					for (int j = 1; j < PNode.length; j++) {
						if (index >= NN[j]) continue;
						inf4Simulate[j][index] = SimulateOne2(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups, j, infNodeMapA, infNodeMapB);
					}
				}
				latch.countDown();
			}, "Thread-S"+i);
			thread.start();
		}
		return latch;
	}

	private void Simulate(int [] PReverse, int [] NReverse, int [] GPReverse, int [] GNReverse, int [] state,
						 int [] ANodes, int [] BNodes, int [] AGroups, int [] BGroups) {
		Arrays.fill(PReverse, -1);
		Arrays.fill(NReverse, -1);
		Arrays.fill(GPReverse, -1);
		Arrays.fill(GNReverse, -1);
		for (int i = 0; i < PNode.length; i++) {
			SimulateOne(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups, i);
		}

	}

	private void SimulateP(int [] PReverse, int [] NReverse, int [] GPReverse, int [] GNReverse, int [] state,
						  int [] ANodes, int [] BNodes, int [] AGroups, int [] BGroups) {
		Arrays.fill(PReverse, -1);
		Arrays.fill(NReverse, -1);
		Arrays.fill(GPReverse, -1);
		Arrays.fill(GNReverse, -1);
		Int2ObjectOpenHashMap<int[]> infNodeMapA = new Int2ObjectOpenHashMap<>();
		Int2ObjectOpenHashMap<int[]> infNodeMapB = new Int2ObjectOpenHashMap<>();
		SimulateOne1(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups, 0, infNodeMapA, infNodeMapB);
		for (int i = 1; i < PNode.length; i++) {
			SimulateOne2(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups, i, infNodeMapA, infNodeMapB);
		}
	}

	private int SimulateOne(int [] PReverse, int [] NReverse, int [] GPReverse, int [] GNReverse, int [] state, int [] ANodes,
							 int [] BNodes, int [] AGroups, int [] BGroups, int numOfP) {
		int [] gState = new int[Group.length];
		int sPos4AN = 0, sPos4BN = 0, sPos4AG = 0, sPos4BG = 0;
		int ePos4AN = 0, ePos4BN = 0, ePos4AG = 0, ePos4BG = 0;
		for(int v:PNode[numOfP]){
			ANodes[ePos4AN] = v;
			ePos4AN++;
		}
		for(int v:CNode){
			BNodes[ePos4BN] = v;
			ePos4BN++;
		}
		System.arraycopy(Active[numOfP], 0, state, 0, state.length);

		int ite = 2;
		int k, pv, nv;
		int lastEPos4AN, lastEPos4BN, lastSPos4AN, lastSPos4BN;
		while((ePos4BN > sPos4BN || ePos4AN > sPos4AN) && ite <= maxSteps) {
			lastEPos4AN = ePos4AN;
			lastEPos4BN = ePos4BN;
			lastSPos4AN = sPos4AN;
			lastSPos4BN = sPos4BN;

			for(;lastSPos4BN < lastEPos4BN; lastSPos4BN++) {
				int v = BNodes[lastSPos4BN];
				int group = groupOfNode[v];
				if(gState[group] != INACTIVE) continue;
				if((nv = GNReverse[group]) == -1) {
					nv = rws.randomNode(group);
					GNReverse[group] = nv;
				}
				if(v == nv) {
					if((pv = GPReverse[group]) == -1) {
						pv = rws.randomNode(group);
						GPReverse[group] = pv;
					}
					if(state[pv] == ite - 1 && r.nextInt(2) == 0) {
						gState[group] = ite;
						AGroups[ePos4AG++] = Group[group].id;
					}else {
						gState[group] = -ite;
						BGroups[ePos4BG++] = Group[group].id;
					}
				}
			}
			for(;lastSPos4AN < lastEPos4AN; lastSPos4AN++) {
				int v = ANodes[lastSPos4AN];
				int group = groupOfNode[v];
				if(gState[group] != 0) continue;
				if((pv = GPReverse[group]) == -1) {
					pv = rws.randomNode(group);
					GPReverse[group] = pv;
				}
				if(v == pv) {
					gState[group] = ite;
					AGroups[ePos4AG++] = group;
				}
			}
			for(;sPos4AG < ePos4AG; sPos4AG++) {
				int v = AGroups[sPos4AG];
				for(int i:nodesPerGroup[v]) {
					if(state[i] <= 0 && r.nextDouble() <= lam[i]) {
						state[i] = ite;
						ANodes[ePos4AN++] = i;
					}
				}
			}
			for(;sPos4BG < ePos4BG; sPos4BG++) {
				int v = BGroups[sPos4BG];
				for(int i:nodesPerGroup[v]) {
					if(state[i] >= 0 && r.nextDouble() <= lam[i]) {
						state[i] = -ite;
						BNodes[ePos4BN++] = i;
					}
				}
			}
			for(;sPos4BN < lastEPos4BN; sPos4BN++) {
				int v = BNodes[sPos4BN];
				for(int i = firstNeighborIndex[v]; i < firstNeighborIndex[v + 1]; i++) {
					int node = neighbor[i];
					if(state[node] != INACTIVE) continue;
					if((nv = NReverse[node]) == -1) {
						int nEdges = getNEdges(node);
						k = r.nextInt(nEdges);
						nv = getNeighbor(node, k);
						NReverse[node] = nv;
					}
					if(v == nv){
						if((pv = PReverse[node]) == -1) {
							int nEdges = getNEdges(node);
							k = r.nextInt(nEdges);
							pv = getNeighbor(node, k);
							PReverse[node] = pv;
						}
						if(state[pv] == ite - 1 && r.nextInt(2) == 0) {
							state[node] = ite;
							ANodes[ePos4AN++] = node;
						}
						else {
							state[node] = -ite;
							BNodes[ePos4BN++] = node;
						}
					}

				}
			}
			for(;sPos4AN < lastEPos4AN; sPos4AN++) {
				int v = ANodes[sPos4AN];
				for(int i = firstNeighborIndex[v]; i < firstNeighborIndex[v + 1]; i++) {
					int node = neighbor[i];
					if(state[node] != INACTIVE) continue;
					if((pv = PReverse[node]) == -1) {
						int nEdges = getNEdges(node);
						k = r.nextInt(nEdges);
						pv = getNeighbor(node, k);
						PReverse[node] = pv;
					}
					if(v == pv) {
						state[node] = ite;
						ANodes[ePos4AN++] = node;
					}
				}
			}

			ite++;
		}
		int count = 0;
		for(int i:state) {
			if(i >= PACTIVE) {
				count++;
			}

		}
		synchronized (this) {
			spreadSum[numOfP] += count;
		}
		return count;
	}

	private int SimulateOne1(int [] PReverse, int [] NReverse, int [] GPReverse, int [] GNReverse, int [] state, int [] ANodes,
							 int [] BNodes, int [] AGroups, int [] BGroups, int numOfP, Int2ObjectOpenHashMap<int[]> infNodeMapA, Int2ObjectOpenHashMap<int[]> infNodeMapB) {
		int [] gState = new int[Group.length];
		int sPos4AN = 0, sPos4BN = 0, sPos4AG = 0, sPos4BG = 0;
		int ePos4AN = 0, ePos4BN = 0, ePos4AG = 0, ePos4BG = 0;
		for(int v:PNode[numOfP]){
			ANodes[ePos4AN] = v;
			ePos4AN++;
		}
		for(int v:CNode){
			BNodes[ePos4BN] = v;
			ePos4BN++;
		}
		System.arraycopy(Active[numOfP], 0, state, 0, state.length);

		int ite = 2;
		int k, pv, nv;
		int lastEPos4AN, lastEPos4BN, lastSPos4AN, lastSPos4BN;
		IntArrayList infNodes = new IntArrayList();
		while((ePos4BN > sPos4BN || ePos4AN > sPos4AN) && ite <= maxSteps) {
			lastEPos4AN = ePos4AN;
			lastEPos4BN = ePos4BN;
			lastSPos4AN = sPos4AN;
			lastSPos4BN = sPos4BN;

			for(;lastSPos4BN < lastEPos4BN; lastSPos4BN++) {
				int v = BNodes[lastSPos4BN];
				int group = groupOfNode[v];
				if(gState[group] != INACTIVE) continue;
				if((nv = GNReverse[group]) == -1) {
					nv = rws.randomNode(group);
					GNReverse[group] = nv;
				}
				if(v == nv) {
					if((pv = GPReverse[group]) == -1) {
						pv = rws.randomNode(group);
						GPReverse[group] = pv;
					}
					if(state[pv] == ite - 1 && r.nextInt(2) == 0) {
						gState[group] = ite;
						AGroups[ePos4AG++] = Group[group].id;
					}else {
						gState[group] = -ite;
						BGroups[ePos4BG++] = Group[group].id;
					}
				}
			}
			for(;lastSPos4AN < lastEPos4AN; lastSPos4AN++) {
				int v = ANodes[lastSPos4AN];
				int group = groupOfNode[v];
				if(gState[group] != 0) continue;
				if((pv = GPReverse[group]) == -1) {
					pv = rws.randomNode(group);
					GPReverse[group] = pv;
				}
				if(v == pv) {
					gState[group] = ite;
					AGroups[ePos4AG++] = group;
				}
			}
			for(;sPos4AG < ePos4AG; sPos4AG++) {
				int v = AGroups[sPos4AG];
				for(int i:nodesPerGroup[v]) {
					if(state[i] <= 0 && r.nextDouble() <= lam[i]) {
						state[i] = ite;
						ANodes[ePos4AN++] = i;
					}
				}
			}
			for(;sPos4BG < ePos4BG; sPos4BG++) {
				int v = BGroups[sPos4BG];
				for(int i:nodesPerGroup[v]) {
					if(state[i] >= 0 && r.nextDouble() <= lam[i]) {
						state[i] = -ite;
						BNodes[ePos4BN++] = i;
					}
				}
			}
			for(;sPos4BN < lastEPos4BN; sPos4BN++) {
				infNodes.clear();
				int v = BNodes[sPos4BN];
				for(int i = firstNeighborIndex[v]; i < firstNeighborIndex[v + 1]; i++) {
					int node = neighbor[i];
					if((nv = NReverse[node]) == -1) {
						int nEdges = getNEdges(node);
						k = r.nextInt(nEdges);
						nv = getNeighbor(node, k);
						NReverse[node] = nv;
					}
					if(v == nv) {
						infNodes.add(node);
						if (state[node] == INACTIVE) {
							if ((pv = PReverse[node]) == -1) {
								int nEdges = getNEdges(node);
								k = r.nextInt(nEdges);
								pv = getNeighbor(node, k);
								PReverse[node] = pv;
							}
							if (state[pv] == ite - 1 && r.nextInt(2) == 0) {
								state[node] = ite;
								ANodes[ePos4AN++] = node;
							} else {
								state[node] = -ite;
								BNodes[ePos4BN++] = node;
							}
						}
					}
				}
				int[] a = new int[infNodes.size()];
				a = infNodes.toArray(a);
				infNodeMapB.put(v, a);
			}
			for(;sPos4AN < lastEPos4AN; sPos4AN++) {
				infNodes.clear();
				int v = ANodes[sPos4AN];
				for(int i = firstNeighborIndex[v]; i < firstNeighborIndex[v + 1]; i++) {
					int node = neighbor[i];
					if((pv = PReverse[node]) == -1) {
						int nEdges = getNEdges(node);
						k = r.nextInt(nEdges);
						pv = getNeighbor(node, k);
						PReverse[node] = pv;
					}
					if(v == pv) {
						infNodes.add(node);
						if (state[node] == INACTIVE) {
							state[node] = ite;
							ANodes[ePos4AN++] = node;
						}
					}
				}
				int[] a = new int[infNodes.size()];
				a = infNodes.toArray(a);
				infNodeMapA.put(v, a);
			}

			ite++;
		}
		int count = 0;
		for(int i:state) {
			if(i >= PACTIVE) {
				count++;
			}

		}
		synchronized (this) {
			spreadSum[numOfP] += count;
		}
		return count;
	}

	private int SimulateOne2(int [] PReverse, int [] NReverse, int [] GPReverse, int [] GNReverse, int [] state, int [] ANodes,
							 int [] BNodes, int [] AGroups, int [] BGroups, int numOfP, Int2ObjectOpenHashMap<int[]> infNodeMapA, Int2ObjectOpenHashMap<int[]> infNodeMapB) {
		int [] gState = new int[Group.length];
		int sPos4AN = 0, sPos4BN = 0, sPos4AG = 0, sPos4BG = 0;
		int ePos4AN = 0, ePos4BN = 0, ePos4AG = 0, ePos4BG = 0;
		for(int v:PNode[numOfP]){
			ANodes[ePos4AN] = v;
			ePos4AN++;
		}
		for(int v:CNode){
			BNodes[ePos4BN] = v;
			ePos4BN++;
		}
		System.arraycopy(Active[numOfP], 0, state, 0, state.length);

		int ite = 2;
		int k, pv, nv;
		int lastEPos4AN, lastEPos4BN, lastSPos4AN, lastSPos4BN;
		IntArrayList infNodes = new IntArrayList();
		while((ePos4BN > sPos4BN || ePos4AN > sPos4AN) && ite <= maxSteps) {
			lastEPos4AN = ePos4AN;
			lastEPos4BN = ePos4BN;
			lastSPos4AN = sPos4AN;
			lastSPos4BN = sPos4BN;

			for(;lastSPos4BN < lastEPos4BN; lastSPos4BN++) {
				int v = BNodes[lastSPos4BN];
				int group = groupOfNode[v];
				if(gState[group] != INACTIVE) continue;
				if((nv = GNReverse[group]) == -1) {
					nv = rws.randomNode(group);
					GNReverse[group] = nv;
				}
				if(v == nv) {
					if((pv = GPReverse[group]) == -1) {
						pv = rws.randomNode(group);
						GPReverse[group] = pv;
					}
					if(state[pv] == ite - 1 && r.nextInt(2) == 0) {
						gState[group] = ite;
						AGroups[ePos4AG++] = Group[group].id;
					}else {
						gState[group] = -ite;
						BGroups[ePos4BG++] = Group[group].id;
					}
				}
			}
			for(;lastSPos4AN < lastEPos4AN; lastSPos4AN++) {
				int v = ANodes[lastSPos4AN];
				int group = groupOfNode[v];
				if(gState[group] != 0) continue;
				if((pv = GPReverse[group]) == -1) {
					pv = rws.randomNode(group);
					GPReverse[group] = pv;
				}
				if(v == pv) {
					gState[group] = ite;
					AGroups[ePos4AG++] = group;
				}
			}
			for(;sPos4AG < ePos4AG; sPos4AG++) {
				int v = AGroups[sPos4AG];
				for(int i:nodesPerGroup[v]) {
					if(state[i] <= 0 && r.nextDouble() <= lam[i]) {
						state[i] = ite;
						ANodes[ePos4AN++] = i;
					}
				}
			}
			for(;sPos4BG < ePos4BG; sPos4BG++) {
				int v = BGroups[sPos4BG];
				for(int i:nodesPerGroup[v]) {
					if(state[i] >= 0 && r.nextDouble() <= lam[i]) {
						state[i] = -ite;
						BNodes[ePos4BN++] = i;
					}
				}
			}
			for(;sPos4BN < lastEPos4BN; sPos4BN++) {
				int v = BNodes[sPos4BN];
				int[] infNodeList;
				if((infNodeList = infNodeMapB.get(v)) != null) {
					for (int node:infNodeList) {
						if(state[node] != INACTIVE) continue;
						if ((pv = PReverse[node]) == -1) {
							int nEdges = getNEdges(node);
							k = r.nextInt(nEdges);
							pv = getNeighbor(node, k);
							PReverse[node] = pv;
						}
						if (state[pv] == ite - 1 && r.nextInt(2) == 0) {
							state[node] = ite;
							ANodes[ePos4AN++] = node;
						} else {
							state[node] = -ite;
							BNodes[ePos4BN++] = node;
						}
					}
					continue;
				}
				for(int i = firstNeighborIndex[v]; i < firstNeighborIndex[v + 1]; i++) {
					int node = neighbor[i];
					if(state[node] != INACTIVE) continue;
					if((nv = NReverse[node]) == -1) {
						int nEdges = getNEdges(node);
						k = r.nextInt(nEdges);
						nv = getNeighbor(node, k);
						NReverse[node] = nv;
					}
					if(v == nv) {
						if ((pv = PReverse[node]) == -1) {
							int nEdges = getNEdges(node);
							k = r.nextInt(nEdges);
							pv = getNeighbor(node, k);
							PReverse[node] = pv;
						}
						if (state[pv] == ite - 1 && r.nextInt(2) == 0) {
							state[node] = ite;
							ANodes[ePos4AN++] = node;
						} else {
							state[node] = -ite;
							BNodes[ePos4BN++] = node;
						}
					}
				}
			}
			for(;sPos4AN < lastEPos4AN; sPos4AN++) {
				int v = ANodes[sPos4AN];
				int[] infNodeList;
				if((infNodeList = infNodeMapA.get(v)) != null) {
					for (int node:infNodeList) {
						if(state[node] != INACTIVE) continue;
						state[node] = ite;
						ANodes[ePos4AN++] = node;
					}
					continue;
				}
				for(int i = firstNeighborIndex[v]; i < firstNeighborIndex[v + 1]; i++) {
					int node = neighbor[i];
					if(state[node] != INACTIVE) continue;
					if((pv = PReverse[node]) == -1) {
						int nEdges = getNEdges(node);
						k = r.nextInt(nEdges);
						pv = getNeighbor(node, k);
						PReverse[node] = pv;
					}
					if(v == pv) {
						state[node] = ite;
						ANodes[ePos4AN++] = node;
					}
				}
			}

			ite++;
		}
		int count = 0;
		for(int i:state) {
			if(i >= PACTIVE) {
				count++;
			}

		}
		synchronized (this) {
			spreadSum[numOfP] += count;
		}
		return count;
	}

	public int getNEdges(int node)
	{
		return firstNeighborIndex[node + 1] - firstNeighborIndex[node];
	}

	public int getNeighbor(int i, int j) {
		return neighbor[firstNeighborIndex[i] + j];
	}

}
