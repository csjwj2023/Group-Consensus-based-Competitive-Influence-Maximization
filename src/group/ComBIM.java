package group;

import java.util.ArrayList;
import java.util.Arrays;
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

public class ComBIM extends Selector {
	public Clustering clustering;
	public Network network;
	public Network[] subnet;
	public double [] EdgeWeight;
	public double [] GroupEdgeWeight;
	public Vertex[] Node;
	public Vertex[] Group;
	public double[] cost;
	public int[] firstNeighborIndex;
	int []neighbor;
	
	public ComBIM(Network network, Clustering clustering, Vertex[] Node, Vertex[] Group,
				  double[] cost, String method, double[] lam) {
		this.clustering = clustering;
		this.network = network;
		this.Node = Node;
		this.Group = Group;
		subnet = network.createSubnetworks(clustering);
		EdgeWeight = new double[network.getNEdges()];
		firstNeighborIndex = new int[clustering.nClusters + 1];
		for(int i=0; i<network.getNEdges(); i++) {
			EdgeWeight[i] = (double) 1 / network.getNEdges(network.neighbor[i]);
		}
		this.cost = cost;
	}
	
	@Override
	public int [] Select(double buget, double epsilon, double delta, Set<Vertex> CNode, int threadNum) {
		long beginTime, endTime;
		int[][] tmp=clustering.getNodesPCluster();
		double B = 0;
		double[] Node_Fraction = new double[clustering.nClusters];
		double[] Cost_Fraction = new double[clustering.nClusters];
		double[] B_A = new double[clustering.nClusters];
		B = buget;
		Set<Vertex> PNode = new HashSet<Vertex>();

		beginTime = System.currentTimeMillis();
		int i,j;
		Map<Integer, Double> map = new HashMap<> ();
		ComoputeWeightBetweenCommunities();
		
		int[] n_Node;
		double Max_buget = 0;
		int Nnodes = 0;
		for(i=0;i<clustering.nClusters;i++) {
			Node_Fraction[i] = subnet[i].nNodes;
			Nnodes += subnet[i].nNodes;
		}
		for(i=0;i<clustering.nClusters;i++) {
			n_Node = tmp[i];
			
			for(int node:n_Node) {
				Cost_Fraction[i] = Cost_Fraction[i] + cost[node];
			}
			Max_buget = Max_buget + Cost_Fraction[i];
		}

		for(i=0;i<clustering.nClusters;i++) {
			Node_Fraction[i] = Node_Fraction[i]/Nnodes;
			Cost_Fraction[i] = Cost_Fraction[i]/Max_buget;
		}
		for(int k=0;k<clustering.nClusters;k++) {
			B_A[k] = B*(Node_Fraction[k] + Cost_Fraction[k])/2;
		}
		
		for(i=0;i<clustering.nClusters;i++) {
			
			map.clear();
			for (j = 0; j < subnet[i].nNodes; j++){
				double degree = 0;
				int v = tmp[i][j];
				for(int k=network.firstNeighborIndex[v]; k<network.firstNeighborIndex[v+1]; k++) {
					degree += EdgeWeight[k];
				}
				map.put(j, degree);
			} 
			ArrayList<Entry<Integer, Double>> list = new ArrayList<Map.Entry<Integer, Double>>(map.entrySet());  
			Collections.sort(list,new Comparator<Map.Entry<Integer, Double>>() {   
				public int compare(Entry<Integer, Double> o1,  
						Entry<Integer, Double> o2) {  
					return o2.getValue().compareTo(o1.getValue());  
				}
			});
			int node;
			for (j = 0; j < subnet[i].nNodes; j++){
				int v = list.get(j).getKey();
				node = tmp[i][v];
				if(cost[node] <= B_A[i]) {
					PNode.add(Node[node]);  
					B_A[i] -= cost[node]; 
				}
			}

			if(B_A[i] > 0) {
				int k = 0;
				double cut = 0;
				for(int h=firstNeighborIndex[i];h<firstNeighborIndex[i+1];h++) {
					if(neighbor[h] < i) {
						continue;
					}
					if(GroupEdgeWeight[h] > cut) {
						cut = GroupEdgeWeight[h];
						k = neighbor[h];
					}
				}
				B_A[k] += B_A[i];
				B_A[i] = 0;
			}
		}
		endTime = System.currentTimeMillis();
		setRunTime((double)endTime - beginTime);
		int[] pnodeIds = new int[PNode.size()];
		int index = 0;
		for (Vertex v:PNode){
			pnodeIds[index++] = v.id;
		}
		return pnodeIds;
	}
	
	public void ComoputeWeightBetweenCommunities(){
		double []tmp= new double[clustering.nClusters];
		int[][] nodes=clustering.getNodesPCluster();
		Set<Integer> num = new HashSet<Integer>();
		firstNeighborIndex[0]=0;
		for (int i = 0; i < clustering.nClusters; i++){
			num.clear();
			for (int j = 0; j < subnet[i].nNodes; j++){
				for(int h=network.firstNeighborIndex[nodes[i][j]];h<network.firstNeighborIndex[nodes[i][j]+1];h++){
					int k=network.neighbor[h];
					int id=clustering.getCluster(k);
					if(id!=i){
						num.add(id);
					}
				}
			}
			firstNeighborIndex[i+1]=firstNeighborIndex[i]+num.size();
		}
		GroupEdgeWeight=new double[firstNeighborIndex[clustering.nClusters]];
		neighbor=new int[firstNeighborIndex[clustering.nClusters]];
		for (int i = 0; i < clustering.nClusters; i++){
			num.clear();
			Arrays.fill(tmp, 0.0);
			for (int j = 0; j < subnet[i].nNodes; j++){
				for(int h=network.firstNeighborIndex[nodes[i][j]];h<network.firstNeighborIndex[nodes[i][j]+1];h++){
					int k=network.neighbor[h];
					int id=clustering.getCluster(k);
					if(id!=i){
						num.add(id);
						tmp[id]+=EdgeWeight[h];
					}
				}
			}
			int j=firstNeighborIndex[i];
			for(int h:num){
				if(tmp[h] != 0.0){
					GroupEdgeWeight[j]=tmp[h]; 
					neighbor[j]=h;
					j++;
				}
			}
		}
	}

}
