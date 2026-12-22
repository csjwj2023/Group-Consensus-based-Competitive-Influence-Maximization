package group;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import influence.FibonHeap;
import influence.FibonNode;
import influence.Vertex;
import source.Clustering;
import source.Network;

public class HeuristicGreedy extends Selector {
	public Clustering clustering;
	public Network network;
	public double [] EdgeWeight;
	public Vertex[] Node;
	public Vertex[] Group;
	private final double[] cost;
	private final double[] lam;
	private final int[][] nodesPerCluster;
	
	public HeuristicGreedy(Network network, Clustering clustering, Vertex[] Node, Vertex[] Group,
						   double[] cost, String method, double[] lam){
		this.clustering = clustering;
		this.network = network;
		this.Node = Node;
		this.Group = Group;
		EdgeWeight = new double[network.getNEdges()];
		for(int i=0; i<network.getNEdges(); i++) {
			EdgeWeight[i] = (double) 1 / network.getNEdges(network.neighbor[i]);
		}
		this.cost = cost;
		this.lam = lam;
		this.nodesPerCluster = clustering.getNodesPerCluster();
	}

	public int[] Select(double buget, double epsilon, double delta, Set<Vertex> CNode, int threadNum) {
		long beginTime, endTime;
		RandomWeightedSample rws = RandomWeightedSample.getInstance();
		int i, j;
		beginTime = System.currentTimeMillis();
		double minCost = cost[0];
		for(double c: cost) {
			if(minCost > c) {
				minCost = c;
			}
		}
		double b = buget;
		double[] groupEff = new double[Group.length];
		for (int k = 0; k < groupEff.length; k++) {
			for(int v:nodesPerCluster[k]) {
				groupEff[k] += lam[v];
			}
		}
		
		int[][] nodesOfCluster = clustering.getNodesPCluster();
		List<FibonNode<Effectness<Vertex, Double>>> nodeList = new ArrayList<>();
		FibonHeap<Effectness<Vertex, Double>> fibonHeap = new FibonHeap<>();
		for(i=0; i<network.nNodes; i++) {
			
			double degree = 0.0;
			for(j=network.firstNeighborIndex[i]; j<network.firstNeighborIndex[i+1]; j++) {
				if(CNode.contains(Node[network.neighbor[j]])) continue;
				degree += EdgeWeight[j];
			}
			degree += rws.getNode2GroupWeight(i) * (groupEff[clustering.getCluster(i)] - lam[i]);
			Effectness<Vertex, Double> e = new Effectness<>(Node[i], degree / cost[i]);
			FibonNode<Effectness<Vertex, Double>> fibonNode = new FibonNode<>(e);
			nodeList.add(fibonNode);
			fibonHeap.push(fibonNode);
		}
		
		Set<Vertex> PNode = new HashSet<>();
		do{
			Effectness<Vertex, Double> eff = fibonHeap.popNode();
			Vertex seed = eff.getKey();
			nodeList.set(seed.id, null);
			if(b >= cost[seed.id] - 1e-6 && !CNode.contains(seed)) {
				b = b - cost[seed.id];
				int cluster = clustering.getCluster(seed.id);
				double edgeWeight = (double) 1 / network.getNEdges(seed.id) / cost[seed.id];
				for(j=network.firstNeighborIndex[seed.id]; j<network.firstNeighborIndex[seed.id+1]; j++) {
					int node = network.neighbor[j];
					FibonNode<Effectness<Vertex, Double>> fib = nodeList.get(node);
					if(fib == null) continue;
					Effectness<Vertex, Double> e;
					e = new Effectness<>(fib.key.getKey(), fib.key.getValue() - edgeWeight);
					fibonHeap.changeKey(fib, e);
				}
				for(int v:nodesOfCluster[cluster]) {
					FibonNode<Effectness<Vertex, Double>> fib = nodeList.get(v);
					if(fib == null) continue;
					Effectness<Vertex, Double> e;
					e = new Effectness<>(fib.key.getKey(), fib.key.getValue() - rws.getNode2GroupWeight(v)*lam[v]);
					fibonHeap.changeKey(fib, e);
				}
				PNode.add(seed);
			}
		}while(b >= minCost - 1e-6 && !fibonHeap.isEmpty());
		
		endTime = System.currentTimeMillis();
		setRunTime((double)endTime - beginTime);
		int[] pnodeIds = new int[PNode.size()];
		int index = 0;
		for (Vertex v:PNode){
			pnodeIds[index++] = v.id;
		}
		return pnodeIds;
	}
	
}
