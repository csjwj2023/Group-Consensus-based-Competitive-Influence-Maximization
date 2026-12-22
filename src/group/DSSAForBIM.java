package group;

import java.util.PriorityQueue;
import java.util.Queue;
import java.util.Set;

import influence.EasySampler;
import influence.IntArraySet;
import influence.Sampler;
import influence.Vertex;
import source.Clustering;
import source.Network;

public class DSSAForBIM extends Selector {
	public Clustering clustering;
	public Network network;
	public double [] cost;
	public Vertex[] Node;
	public Vertex[] Group;
	
	public DSSAForBIM(Network network, Clustering clustering, Vertex[] Node, Vertex[] Group,
					  double[] cost, String method, double[] lam){
		this.clustering = clustering;
		this.network = network;
		this.Node = Node;
		this.Group = Group;
		this.cost = cost;
	}

	
	public int[] Select(double budget, double epsilon, double delta, Set<Vertex> CNode, int threadNum) {
		long beginTime, endTime;
		double minCost;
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

		double ee = 1 - 1 / Math.pow(Math.E, 0.5);
		int N = network.nNodes;
		double t0 = 2 * Math.pow((ee * Math.pow(Math.log(6 / delta), 0.5) + Math.pow(ee * (lnCombinations(N, kmax) + Math.log(6 / delta)), 0.5)), 2);
		double tt = t0 * N / Math.pow(epsilon, 2) / kmax;
		int Nmax = (int) Math.round(tt);
		beginTime = System.currentTimeMillis();
		
		Sampler sampler = new EasySampler(clustering, network, Node);
		IntArraySet PNode = DSSAForBMC.calSeed(sampler, epsilon, delta, Nmax, Node, budget, cost, minCost, threadNum);
		
		endTime = System.currentTimeMillis();
		setRunTime((double)endTime - beginTime);
		return PNode.toArray();
	}
	
	private static double lnCombinations(int n, int m) {
		double a = 0;
		double b = 0;
		for(int i=1; i<=m; i++) {
			a += Math.log(i);
			b += Math.log(n - i + 1);
		}
		return b - a;
	}
}
