package group;

import java.util.ArrayList;
import java.util.Random;

import source.Clustering;
import source.Network;

public class SelectSN {
	public Clustering clustering;
	public Network network;
	public static ArrayList<Integer> seeds=new ArrayList<Integer>();
	public static ArrayList<Integer> CNode=new ArrayList<Integer>();
	public static Network[] subnet;
	int [][]tmp; 
	public SelectSN(Network network, Clustering clustering){
		this.clustering=clustering;
		this.network=network;
		subnet=network.createSubnetworks(clustering);
		tmp=clustering.getNodesPCluster();
	}

	public int [][] selectByPercent(double percent, long randomSeed){
		Random r = new Random(randomSeed);
		int [][]B_Set=new int [clustering.nClusters][];
		int num=0;
		double tmp=0;
		if(subnet.length==1)
			return null;
		int count = 0;
		for(int i=0;i<subnet.length;i++){//percent
			if(r.nextDouble() > percent) {
				continue;
			}
			if(subnet[i].nNodes==1){
				B_Set[i]=null;
				continue;
			}
			tmp=Math.log(subnet[i].nNodes) / Math.log(2);
			num=(int)Math.ceil(tmp);
			count += num;
			B_Set[i] = randomM(num, subnet[i].nNodes, r);
		}
		System.out.println("SN size: " + count);
		return B_Set;
	}
	
	private static int[] randomM(int m, int n, Random r) {
		int[] list = new int[m];
		int a = m;
		int b = n;
		int idx = 0;
		for(int i = 0; i < n; i++) {
			if(r.nextInt(b) < a) {
				list[idx++] = i;
				a--;
			}
			b--;
		}
		return list;
	}
	
}
