package group;

import influence.*;
import source.Clustering;
import source.Network;

import java.util.Set;

public class OPIMForIM extends Selector {
	public Clustering clustering;
	public Network network;
	public double [] cost;
	public Vertex[] Node;
	public Vertex[] Group;
	boolean isLR;
	double[] lam;
	int mode;

	public OPIMForIM(Network network, Clustering clustering, Vertex[] Node, Vertex[] Group,
					 double[] cost, boolean isLR, double[] lam, int mode){
		this.clustering = clustering;
		this.network = network;
		this.Node = Node;
		this.Group = Group;
		this.cost = cost;
		this.isLR = isLR;
		this.lam = lam;
		this.mode = mode;
	}

	public int[] Select(double budget, double epsilon, double delta, Set<Vertex> CNode, int threadNum) {
		long beginTime, endTime;
		double minCost;
		int kmax = (int) budget;
		minCost = 1;
		int B = (int) Math.round(budget);
		double ee = 1 - 1 / Math.E;
		int N = network.nNodes;
		double t0 = 2 * Math.pow((ee * Math.pow(Math.log(6 / delta), 0.5) + Math.pow(ee * (lnCombinations(N, kmax) + Math.log(6 / delta)), 0.5)), 2);
		double tt = t0 * N / Math.pow(epsilon, 2) / kmax;
		int N0 = (int) Math.round(t0);
		int Nmax = (int) Math.round(Math.min(tt, 2.0E9));
		beginTime = System.currentTimeMillis();

		Sampler sampler = GCLTSampler.get(clustering, network, CNode, Node, Group, isLR, lam);
		IntArraySet PNode = OPIMForMC.calSeed(sampler, epsilon, delta, N0, mode, Nmax, Node, B, cost, minCost, threadNum);
		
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

	public boolean getLR() {
		return isLR;
	}
}
