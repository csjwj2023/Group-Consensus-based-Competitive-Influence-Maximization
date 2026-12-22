package group;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.Random;

import source.Clustering;
import source.Network;

public class RandomWeightedSample {
	private Network network;
	private Clustering clustering;
	private int[][] nodesPerCluster;
	private int[][] A;
	private int[][] Probs;
	private int[] sum;
	private Random random;
	public static RandomWeightedSample rws;
	
	private RandomWeightedSample(Network network, Clustering clustering) {
		random = new Random();
		this.network = network;
		this.clustering = clustering;
		nodesPerCluster = clustering.getNodesPCluster();
		sum = new int[nodesPerCluster.length];
		A = new int[nodesPerCluster.length][];
		Probs = new int[nodesPerCluster.length][];
		for(int i = 0; i < A.length; i++) {
			int l = nodesPerCluster[i].length;
			A[i] = new int[l];
			Probs[i] = new int[l];
			int j;
			for(j = 0; j < l; j++) {
				int v = nodesPerCluster[i][j];
				int inGroupEdges = 0;
				for (int k = network.firstNeighborIndex[v]; k < network.firstNeighborIndex[v+1]; k++) {
					int neighbor = network.neighbor[k];
					if(clustering.getCluster(neighbor) == i){
						inGroupEdges ++;
					}
				}
				Probs[i][j] = inGroupEdges + 1;
				sum[i] += Probs[i][j];
			}
			int avg = sum[i] / l;
			int mIndex = sum[i] % l;
			Queue<Integer> overQ = new ArrayDeque<>();
			Queue<Integer> belowQ = new ArrayDeque<>();
			for(j = 0; j < mIndex; j++) {
				if(Probs[i][j] > avg + 1) {
					overQ.offer(j);
				} else if(Probs[i][j] < avg + 1) {
					belowQ.offer(j);
				}
			}
			for(; j < l; j++) {
				if(Probs[i][j] > avg) {
					overQ.offer(j);
				} else if(Probs[i][j] < avg) {
					belowQ.offer(j);
				}
			}
			while(!overQ.isEmpty()) {
				int a = overQ.poll();
				int b = belowQ.poll();
				int aMax = a < mIndex ? avg + 1 : avg;
				int bMax = b < mIndex ? avg + 1 : avg;
				Probs[i][a] -= bMax - Probs[i][b];
				A[i][b] = a;
				if(Probs[i][a] > aMax) {
					overQ.offer(a);
				} else if(Probs[i][a] < aMax) {
					belowQ.offer(a);
				}
			}
		}
	}
	
	public static void setInstance(Network network, Clustering clustering) {
		rws = new RandomWeightedSample(network, clustering);
	}
	
	public static RandomWeightedSample getInstance() {
		return rws;
	}
	
	public int randomNode(int group) {
		int x = random.nextInt(sum[group]);
		int y = x / A[group].length;
		x = x % A[group].length;
		if(Probs[group][x] > y) {
			return nodesPerCluster[group][x];
		} else {
			return nodesPerCluster[group][A[group][x]];
		}
	}
	
	public double getNode2GroupWeight(int node) {
		int group = clustering.getCluster(node);
		return (double) (network.getNEdges(node) + 1) / sum[group];
	}

}
