package influence;

import group.RandomWeightedSample;
import source.Clustering;
import source.Network;

import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public class ApproSimulate {
	int [] groupOfNode; // group id of Node[index]
	int [] firstNeighborIndex;
	int [] neighbor;
	int [][] nodesPerGroup; // nodes id of each group
	int [] Active; // initial active node state
	static final int PACTIVE = 1;
	static final int NACTIVE = -1;
	static final int INACTIVE = 0;
	static Random r = new Random();
	int[] CNode; // competitors
	int[] PNode; // seed set
	final Vertex [] Node; // source node list
	Vertex [] Group; // sup node list of groups
	double[] lam;
	double Delta;
	static final double e = Math.E;
	ArrayList<ArrayList<Vertex>> graphP; // p sample group with each node a reachable node list
	ArrayList<ArrayList<Vertex>> graphN; // n sample graph

	RandomWeightedSample rws;
	int[] inf4Simulate;
	double sigma4Simulate = 0.0;
	double spreadSum = 0.0;
	double spreadSteps = 0.0;
	double NspreadSum = 0.0;
	double epsilon;
	double numActByGroup;
	int maxSteps = 200;
	final double[] nodesByStep = new double[maxSteps];
	double[] nodesByStepG = new double[maxSteps];
	double[] iteTimes = new double[maxSteps];


	public ApproSimulate(Clustering clustering, Network network,
							 int[] CNode, int[] PNode, double epsilon, double delta,
							 Vertex [] Node, Vertex [] Group, double[] lam){
		this.firstNeighborIndex = network.firstNeighborIndex;
		this.neighbor = network.neighbor;
		this.groupOfNode = clustering.getClusters();
		this.CNode = CNode;
		this.PNode = PNode;
		this.rws = RandomWeightedSample.getInstance();
		Active = new int[Node.length];
		for(int v:CNode) {
			Active[v] = NACTIVE;
		}
		for(int v:this.PNode) {
			Active[v] = PACTIVE;
		}
		this.Node = Node;
		this.Group = Group;
		this.nodesPerGroup = clustering.getNodesPCluster();
		this.Delta = delta;
		this.epsilon = epsilon;
		if(lam == null) {
			lam = new double[Node.length];
			Arrays.fill(lam, 1.0);
		}
		this.lam = lam;
	}

	public double simulation(int threadNum) {
		return simulationAprFixedTimes(10000, threadNum);
	}

	public TwoTuple<Double, Integer> simulationApr(int threadNum) {
		spreadSum = 0.0;
		int N = Node.length;
		final double ST = (double) N * 4 * (e - 2) * Math.log(8 / Delta) / 0.25;
		AtomicInteger ite = new AtomicInteger(0);
		final CountDownLatch latch0 = getCountDownLatchWithStopT(threadNum, ST, ite);
		try {
			latch0.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}
		int N1 = ite.getAndIncrement();
		double mu = spreadSum / N1 / N;

		int N2 = (int) ((double) 8 * (e - 2) * Math.log(4 / Delta) / epsilon / mu);
		spreadSum = 0.0;
		sigma4Simulate = 0.0;
		final CountDownLatch latch1 = getCountDownLatchWithSigma(threadNum, N2, true);
		try {
			latch1.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}
		double sigma = sigma4Simulate / N2 / N / N;

		spreadSum = 0.0;
		double a = 2 * sigma;
		double b = 2 * epsilon * mu;
		final int NN;
		if(a > b) {
			NN = (int) ((double) 9 * (e - 2) * Math.log(8 / Delta) * a / epsilon / epsilon / mu / mu);
		} else {
			NN = (int) ((double) 9 * (e - 2) * Math.log(8 / Delta) * b / epsilon / epsilon / mu / mu);
		}
		final CountDownLatch latch = getCountDownLatchWithSigma(threadNum, NN, false);
		try {
			latch.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}

		spreadSum = spreadSum / NN;
		return new TwoTuple<>(spreadSum, N1 + 2*N2 + NN);
	}

	public double simulationAprFixedTimes(int numOfTimes, int threadNum) {
		spreadSum = 0.0;
		spreadSteps = 0.0;
		numActByGroup = 0.0;
		inf4Simulate = new int[numOfTimes];
		final CountDownLatch latch = getCountDownLatch(threadNum, numOfTimes);
		try {
			latch.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}
		spreadSum = spreadSum / numOfTimes;
		spreadSteps = spreadSteps / numOfTimes;
		numActByGroup = numActByGroup / numOfTimes;
		return spreadSum;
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
				int index;
				while((index = ite.getAndIncrement()) < NN) {
					inf4Simulate[index] = Simulate(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups);
				}
				latch.countDown();
			}, "Thread-S"+i);
			thread.start();
		}
		return latch;
	}

	private CountDownLatch getCountDownLatchWithStopT(int threadNum, double stopT, AtomicInteger ite) {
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
                do {
                    Simulate(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups);
					ite.incrementAndGet();
                } while (!(spreadSum >= stopT));
				latch.countDown();
			}, "Thread-S"+i);
			thread.start();
		}
		return latch;
	}

	private CountDownLatch getCountDownLatchWithSigma(int threadNum, int NN, boolean sigma) {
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
				if(sigma) {
					while(ite.getAndIncrement() < NN) {
						int count1 = Simulate(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups);
						int count2 = Simulate(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups);
						double sig = Math.pow(count2 - count1, 2) / 2;
						synchronized (Node) {
							sigma4Simulate += sig;
						}
					}
				} else {
					while(ite.getAndIncrement() < NN) {
						Simulate(PReverse, NReverse, GPReverse, GNReverse, state, ANodes, BNodes, AGroups, BGroups);
					}
				}
				latch.countDown();
			}, "Thread-S"+i);
			thread.start();
		}
		return latch;
	}

	public double simulationCLT(int threadNum, int numOfTimes, boolean Nspread) {
		return simulationCLT(threadNum, numOfTimes, Nspread, false);
	}

	public double simulationCLT(int threadNum, int numOfTimes, boolean Nspread, boolean testStep) {
		spreadSum = 0.0;
		spreadSteps = 0.0;
		NspreadSum = 0.0;
		final int NN = numOfTimes;
		final int L = Node.length;
		AtomicInteger ite = new AtomicInteger(0);
		final CountDownLatch latch = new CountDownLatch(threadNum);
		for(int i = 1; i <= threadNum; i++) {
			Thread thread = new Thread(()->{
				int [] PReverse = new int[L];
				int [] NReverse = new int[L];
				int [] state = new int[L];
				int [] ANodes = new int[L];
				int [] BNodes = new int[L];
				while(ite.getAndIncrement() < NN) {
					SimulateCLT(PReverse, NReverse, state, ANodes, BNodes, testStep);
				}
				latch.countDown();
			}, "Thread-CLT"+i);
			thread.start();
		}
		try {
			latch.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}

		spreadSum = spreadSum / NN;
		spreadSteps = spreadSteps / NN;
		NspreadSum = NspreadSum / NN;
		if(Nspread) {
			System.out.println(NspreadSum);
		}
		return spreadSum;
	}

	public int getNEdges(int node)
	{
		return firstNeighborIndex[node + 1] - firstNeighborIndex[node];
	}

	public int getNeighbor(int i, int j) {
		return neighbor[firstNeighborIndex[i] + j];
	}

	private int Simulate(int [] PReverse, int [] NReverse, int [] GPReverse, int [] GNReverse, int [] state,
						 int [] ANodes, int [] BNodes, int [] AGroups, int [] BGroups) {
		int [] gState = new int[Group.length];
		int sPos4AN = 0, sPos4BN = 0, sPos4AG = 0, sPos4BG = 0;
		int ePos4AN = 0, ePos4BN = 0, ePos4AG = 0, ePos4BG = 0;
		for(int v:PNode){
			ANodes[ePos4AN] = v;
			ePos4AN++;
		}
		for(int v:CNode){
			BNodes[ePos4BN] = v;
			ePos4BN++;
		}
		int[] ePos4ABN = new int[]{ePos4AN, ePos4BN};
		int[] ePos4ABG = new int[]{ePos4AG, ePos4BG};
		System.arraycopy(Active, 0, state, 0, state.length);
		Arrays.fill(PReverse, -1);
		Arrays.fill(NReverse, -1);
		Arrays.fill(GPReverse, -1);
		Arrays.fill(GNReverse, -1);
		int ite = 2;
		int actByGroup = 0;
		int lastEPos4AN, lastEPos4BN, lastSPos4AN, lastSPos4BN;
		while(ePos4ABN[1] > sPos4BN || ePos4ABN[0] > sPos4AN) {
			lastEPos4AN = ePos4ABN[0];
			lastEPos4BN = ePos4ABN[1];
			lastSPos4AN = sPos4AN;
			lastSPos4BN = sPos4BN;

			for(;lastSPos4BN < lastEPos4BN; lastSPos4BN++) {
				spread4BG(GPReverse, GNReverse, state, AGroups, BGroups, gState, ite, ePos4ABG, BNodes[lastSPos4BN]);
			}
			for(;lastSPos4AN < lastEPos4AN; lastSPos4AN++) {
				spread4AG(GPReverse, AGroups, gState, ite, ePos4ABG, ANodes[lastSPos4AN]);
			}
			for(;sPos4AG < ePos4ABG[0]; sPos4AG++) {
				actByGroup += activateByAG(state, ANodes, ite, ePos4ABN, AGroups[sPos4AG]);
			}
			for(;sPos4BG < ePos4ABG[1]; sPos4BG++) {
				activateByBG(state, BNodes, ite, ePos4ABN, BGroups[sPos4BG]);
			}
			for(;sPos4BN < lastEPos4BN; sPos4BN++) {
				int v = BNodes[sPos4BN];
				for(int i = firstNeighborIndex[v]; i < firstNeighborIndex[v + 1]; i++) {
					spread4BN(PReverse, NReverse, state, ANodes, BNodes, i, v, ite, ePos4ABN);
				}
			}
			for(;sPos4AN < lastEPos4AN; sPos4AN++) {
				int v = ANodes[sPos4AN];
				for(int i = firstNeighborIndex[v]; i < firstNeighborIndex[v + 1]; i++) {
					spread4AN(PReverse, state, ANodes, i, v, ite, ePos4ABN);
				}
			}
			ite++;
		}
		int count = 0;
		for(int i:state) {
			count += countAN(i);
		}
		synchronized (this) {
			spreadSum += count;
			spreadSteps += ite - 2;
			numActByGroup += actByGroup;
		}
		return count;
	}

	private static int countAN(int i) {
		if(i >= PACTIVE) {
			return 1;
		}
		return 0;
	}

	private void spread4AN(int[] PReverse, int[] state, int[] ANodes, int i, int v, int ite, int[] ePos4ABN) {
		int k;
		int pv;
		int node = neighbor[i];
		if(state[node] != INACTIVE) return;
		if((pv = PReverse[node]) == -1) {
			int nEdges = getNEdges(node);
			k = r.nextInt(nEdges);
			pv = getNeighbor(node, k);
			PReverse[node] = pv;
		}
		if(v == pv) {
			state[node] = ite;
			ANodes[ePos4ABN[0]++] = node;
		}
	}

	private void spread4BN(int[] PReverse, int[] NReverse, int[] state, int[] ANodes, int[] BNodes, int i, int v, int ite, int[] ePos4ABN) {
		int k;
		int pv, nv;
		int node = neighbor[i];
		if(state[node] != INACTIVE) return;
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
				ANodes[ePos4ABN[0]++] = node;
			}
			else {
				state[node] = -ite;
				BNodes[ePos4ABN[1]++] = node;
			}
		}
	}

	private void activateByBG(int[] state, int[] BNodes, int ite, int[] ePos4ABN, int BGroups) {
        for(int i:nodesPerGroup[BGroups]) {
			if(state[i] >= 0 && r.nextDouble() <= lam[i]) {
				state[i] = -ite;
				BNodes[ePos4ABN[1]++] = i;
			}
		}
	}

	private int activateByAG(int[] state, int[] ANodes, int ite, int[] ePos4ABN, int AGroups) {
		int actByGroup = 0;
        for(int i:nodesPerGroup[AGroups]) {
			if(state[i] <= 0 && r.nextDouble() <= lam[i]) {
				state[i] = ite;
				ANodes[ePos4ABN[0]++] = i;
				actByGroup++;
			}
		}
		return actByGroup;
	}

	private void spread4AG(int[] GPReverse, int[] AGroups, int[] gState, int ite, int[] ePos4ABG, int ANodes) {
		int pv;
        int group = groupOfNode[ANodes];
		if(gState[group] != 0) return;
		if((pv = GPReverse[group]) == -1) {
			pv = rws.randomNode(group);
			GPReverse[group] = pv;
		}
		if(ANodes == pv) {
			gState[group] = ite;
			AGroups[ePos4ABG[0]++] = group;
		}
	}

	private void spread4BG(int[] GPReverse, int[] GNReverse, int[] state, int[] AGroups, int[] BGroups, int[] gState, int ite, int[] ePos4ABG, int BNodes) {
		int pv, nv;
        int group = groupOfNode[BNodes];
		if(gState[group] != INACTIVE) return;
		if((nv = GNReverse[group]) == -1) {
			nv = rws.randomNode(group);
			GNReverse[group] = nv;
		}
		if(BNodes == nv) {
			if((pv = GPReverse[group]) == -1) {
				pv = rws.randomNode(group);
				GPReverse[group] = pv;
			}
			if(state[pv] == ite - 1 && r.nextInt(2) == 0) {
				gState[group] = ite;
				AGroups[ePos4ABG[0]++] = Group[group].id;
			}else {
				gState[group] = -ite;
				BGroups[ePos4ABG[1]++] = Group[group].id;
			}
		}
	}


	private int SimulateCLT(int [] PReverse, int [] NReverse, int [] state, int [] ANodes, int [] BNodes, boolean testStep) {
		int sPos4AN = 0, sPos4BN = 0;
		int ePos4AN = 0, ePos4BN = 0;
		for(int v:PNode){
			ANodes[ePos4AN] = v;
			ePos4AN++;
		}
		for(int v:CNode){
			BNodes[ePos4BN] = v;
			ePos4BN++;
		}

		System.arraycopy(Active, 0, state, 0, state.length);
		Arrays.fill(PReverse, -1);
		Arrays.fill(NReverse, -1);
		int ite = 2;
		int k, pv, nv;
		int lastEPos4AN, lastEPos4BN;
		while(ePos4BN > sPos4BN || ePos4AN > sPos4AN) {
			lastEPos4AN = ePos4AN;
			lastEPos4BN = ePos4BN;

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

			if(testStep && ite <= maxSteps) {
				int countInStep = 0;
				for(int i:state) {
					if(i == ite) {
						countInStep++;
					}
				}
				synchronized (nodesByStep) {
					nodesByStep[ite-1] += countInStep;
					iteTimes[ite-1] += 1;
				}
			}
			ite++;
		}
		int count = 0;
		int ncount = 0;
		for(int i:state) {
			if(i >= PACTIVE) {
				count++;
			} else if(i <= NACTIVE) {
				ncount++;
			}

		}
		synchronized (this) {
			spreadSum += count;
			spreadSteps += ite - 2;
			NspreadSum += ncount;
		}
		return count;
	}

	public Double getNumActByGroup() {
		return numActByGroup;
	}

	public Double getSpreadSteps() {
		return spreadSteps;
	}

	public double getSpreadByStep(int i, int numOfTimes) {
		if(i < maxSteps){
			return nodesByStep[i] / numOfTimes;
		}
		return 0.0;
	}

}
