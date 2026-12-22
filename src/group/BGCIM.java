package group;

import java.util.PriorityQueue;
import java.util.Queue;
import java.util.Set;

import influence.IntArraySet;
import influence.GCLTSampler;
import influence.Sampler;
import influence.Vertex;
import source.Clustering;
import source.Network;

public class BGCIM extends Selector {
	public Clustering clustering;
	public Network network;
	public double [] cost;
	public Vertex[] Node;
	public Vertex[] Group;
	boolean isLR;
	double[] lam;

	public BGCIM(Network network, Clustering clustering, Vertex[] Node, Vertex[] Group,
				 double[] cost, String method, double[] lam){
		this.clustering = clustering;
		this.network = network;
		this.Node = Node;
		this.Group = Group;
		this.cost = cost;
		this.lam = lam;
		this.isLR = method.contains("LR");
	}

	@Override
	public int [] Select(double budget, double epsilon, double delta, Set<Vertex> CNode, int threadNum) {
		long beginTime, endTime;
		double minCost;
		double E = Math.E;
		int kmax = 0;
		Queue<Double> tmpCost = new PriorityQueue<>();
		for(double c:cost) {
			tmpCost.offer(c);
		}
		minCost = tmpCost.peek();
		double tmpB = budget;
		while(!tmpCost.isEmpty()) {
			double c = tmpCost.poll();
			if(c < tmpB) {
				kmax++;
				tmpB -= c;
			}
		}

		double ee = 1 - 1 / Math.pow(E, 0.5);
		int N = network.nNodes;
		double t0 = 2 * Math.pow((ee * Math.pow(Math.log(6 / delta), 0.5) + Math.pow(ee * (lnCombinations(N, kmax) + Math.log(6 / delta)), 0.5)), 2);
		double tt = t0 * N / Math.pow(epsilon, 2) / kmax;
		int N0 = (int) Math.round(t0);
		int Nmax = (int) Math.round(tt);
		beginTime = System.currentTimeMillis();
		
		Sampler sampler = GCLTSampler.get(clustering, network, CNode, Node, Group, isLR, lam);
		IntArraySet PNode = OPIMForBMC.calSeed(sampler, epsilon, delta, N0, 1, Nmax, Node, budget, cost, minCost, threadNum);
		
		endTime = System.currentTimeMillis();
		setRunTime(endTime - beginTime);

		return PNode.toArray();
	}
	
	public static double lnCombinations(int n, int m) {
		double a = 0;
		double b = 0;
		for(int i=1; i<=m; i++) {
			a += Math.log(i);
			b += Math.log(n - i + 1);
		}
		return b - a;
	}
	
	public boolean getLR() {
		return isLR;
	}

	public void setLam(double[] lam) {
		this.lam = lam;
	}
}
