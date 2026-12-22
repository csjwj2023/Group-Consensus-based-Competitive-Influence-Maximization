package group;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;

import influence.Vertex;
import source.Clustering;
import source.Network;

public class MaxDegree extends Selector {
	public Clustering clustering;
	public Network network;
	public double [] EdgeWeight;
	public Vertex[] Node;
	public Vertex[] Group;
	public double[] cost;
	public Map<Integer, Double> degree_map= new HashMap<Integer, Double>();
	
	public MaxDegree(Network network, Clustering clustering, Vertex[] Node, Vertex[] Group,
					 double[] cost, String method, double[] lam) {
		this.clustering = clustering;
		this.network = network;
		this.Node = Node;
		this.Group = Group;
		EdgeWeight = new double[network.getNEdges()];
		for(int i=0; i<network.getNEdges(); i++) {
			EdgeWeight[i] = (double) 1 / network.getNEdges(network.neighbor[i]);
		}
		this.cost = cost;
	}
	
	@Override
	public int[] Select(double buget, double epsilon, double delta, Set<Vertex> CNode, int threadNum) {
		long beginTime, endTime;
		int i, j;
		double b = buget;
		beginTime = System.currentTimeMillis();
		double minCost = cost[0];
		for(double c: cost) {
			if(minCost > c) {
				minCost = c;
			}
		}
		
		for(i=0; i<network.nNodes; i++) {
			if(CNode.contains(Node[i])) continue;
			double degree = 0;
			for(j=network.firstNeighborIndex[i]; j<network.firstNeighborIndex[i+1]; j++) {
				degree += EdgeWeight[j];
			}
			degree_map.put(i, degree);
		}
		ArrayList<Entry<Integer, Double>> degree_list = new ArrayList<Map.Entry<Integer, Double>>(degree_map.entrySet());
		Collections.sort(degree_list,new Comparator<Map.Entry<Integer, Double>>() {
			public int compare(Entry<Integer, Double> o1,  
					Entry<Integer, Double> o2) {  
				return o2.getValue().compareTo(o1.getValue());  
			}  
		});

		int index = 0;
		Set<Vertex> PNode = new HashSet<>();
		do{
			int seed = degree_list.get(index).getKey();
			if(b - cost[seed] >= -1e-6) {
				b = b - cost[seed];
			}
			else {
				index++;
				continue;
			}
			PNode.add(Node[seed]);
			index++;
		}while(b - minCost >= -1e-6 && (index < degree_list.size()));
		
		endTime = System.currentTimeMillis();
		setRunTime((double)endTime - beginTime);

		int[] pnodeIds = new int[PNode.size()];
		int idx = 0;
		for (Vertex v:PNode){
			pnodeIds[idx++] = v.id;
		}
		return pnodeIds;
	}
	
}
