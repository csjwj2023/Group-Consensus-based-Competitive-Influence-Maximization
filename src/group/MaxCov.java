package group;

import influence.IntArraySet;
import influence.Vertex;
import it.unimi.dsi.fastutil.doubles.DoubleHeapIndirectPriorityQueue;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntHeapIndirectPriorityQueue;

import java.util.*;

public class MaxCov {

	public static double getMaxCoverage(List<Vertex[]> RRSet, Vertex[] Node, int budget, IntArraySet seed,
										double[] cost, int[] firstCov, List<IntArrayList> setIndex, double minCost, double delta1) {
		int B = budget;
		int numOfNodes = Node.length;
		seed.clear();
		int [] nodeEff = new int[numOfNodes];
		int [] heap = new int[numOfNodes];
		for(int i=0; i<numOfNodes; i++) {
			heap[i] = i;
			if(firstCov[i] <= 0) {
				continue;
			}
			nodeEff[i] = firstCov[i];
		}

		IntHeapIndirectPriorityQueue covQueue = new IntHeapIndirectPriorityQueue(nodeEff, heap, (o1, o2) -> {
			if(o2 - o1 > 0) return 1;
			else if(o2 - o1 < 0) return -1;
			else return 0;
		});


		boolean[] isCovered = new boolean[RRSet.size()];

		// Number of has been covered sets.
		int[] secondCov = new int[numOfNodes];
		Arrays.fill(secondCov, 0);
		int coverage = 0;
		List<Integer> calList = new ArrayList<>();

		while(!(B < 1 || covQueue.isEmpty())) {
			int maxCovPerCost = -1;
			int maxVertex = -1;
			calList.clear();

			while(!covQueue.isEmpty() && nodeEff[covQueue.first()] > maxCovPerCost) {
				int node = covQueue.dequeue();

				int covPCost = (firstCov[node] - secondCov[node]);
				nodeEff[node] = covPCost;
				calList.add(node);
				if(covPCost > maxCovPerCost) {
					maxCovPerCost = covPCost;
					maxVertex = node;
				}
			}
			if(maxVertex == -1) break;

			for(Integer e:calList) {
				if(e != maxVertex) {
					covQueue.enqueue(e);
				}
			}

			seed.add(maxVertex);
			coverage += maxCovPerCost;
			B -= 1;

			for (int i:setIndex.get(maxVertex)){
				if(isCovered[i]){
					continue;
				}
				Vertex[] verSet = RRSet.get(i);
				for(Vertex u:verSet) {
					secondCov[u.id]++;
				}
				isCovered[i] = true;
			}
		}
		return coverage;
	}

	//with theoretical max coverage
	public static double getMaxCovWithUpBound(List<Vertex[]> RRSet, Vertex[] Node, int budget, IntArraySet seed,
											  int[] firstCov, List<IntArrayList> setIndex, double minCost, double delta1) {
		int B = budget;
		int numOfNodes = Node.length;
		seed.clear();
		int [] nodeEff = new int[numOfNodes];
		int [] heap = new int[numOfNodes];
		for(int i=0; i<numOfNodes; i++) {
			heap[i] = i;
			if(firstCov[i] <= 0) {
				continue;
			}
			nodeEff[i] = firstCov[i];
		}

		IntHeapIndirectPriorityQueue covQueue = new IntHeapIndirectPriorityQueue(nodeEff, heap, (o1, o2) -> {
			if(o2 - o1 > 0) return 1;
			else if(o2 - o1 < 0) return -1;
			else return 0;
		});


		boolean[] isCovered = new boolean[RRSet.size()];

		// Number of has been covered sets.
		int[] secondCov = new int[numOfNodes];
		Arrays.fill(secondCov, 0);
		int coverage = 0;
		List<Integer> calList = new ArrayList<>();

		//theoretical max coverage
		int maxInf = coverage;
		int budget2 = budget;
		while(budget2  > 0){
			int cNode;
			if(!covQueue.isEmpty()) {
				cNode = covQueue.first();
				if (nodeEff[cNode] <= 0) break;
                maxInf += firstCov[cNode] - secondCov[cNode];
                budget2 -= 1;
                covQueue.dequeue();
				calList.add(cNode);
			}
			else {
				break;
			}
		}
		for(int v:calList) {
			covQueue.enqueue(v);
		}

		while(!(B < minCost || covQueue.isEmpty())) {
			int maxCovPerCost = -1;
			int maxVertex = -1;
			calList.clear();

			while(!covQueue.isEmpty() && nodeEff[covQueue.first()] > maxCovPerCost) {
				int node = covQueue.dequeue();

				int covPCost = (firstCov[node] - secondCov[node]);
				nodeEff[node] = covPCost;
				calList.add(node);
				if(covPCost > maxCovPerCost) {
					maxCovPerCost = covPCost;
					maxVertex = node;
				}
			}
			if(maxVertex == -1) break;

			for(Integer e:calList) {
				if(e != maxVertex) {
					covQueue.enqueue(e);
				}
			}

			seed.add(maxVertex);
			coverage += (int) maxCovPerCost;
			B -= 1;

			for (int i:setIndex.get(maxVertex)){
				if(isCovered[i]){
					continue;
				}
				Vertex[] verSet = RRSet.get(i);
				for(Vertex u:verSet) {
					secondCov[u.id]++;
				}
				isCovered[i] = true;
			}
		}

		double fixMaxInf = maxInf * (1 - 1 / Math.E);
		return Math.min(fixMaxInf, coverage);
	}

	public static double getMaxCovOfSPBA(List<Vertex[]> RRSet, Vertex[] Node, double budget, IntArraySet seed,
										 double[] cost, int[] firstCov, List<IntArrayList> setIndex, double minCost, double delta1) {
		double B = budget;
		int numOfNodes = Node.length;
		seed.clear();
		double [] nodeEff = new double[numOfNodes];
		int [] heap = new int[numOfNodes];
		for(int i=0; i<numOfNodes; i++) {
			heap[i] = i;
			if(firstCov[i] <= 0) {
				continue;
			}
			nodeEff[i] = (double) firstCov[i] / cost[i];
		}

		DoubleHeapIndirectPriorityQueue covQueue = new DoubleHeapIndirectPriorityQueue(nodeEff, heap, (o1, o2) -> {
			if(o2 - o1 > 0) return 1;
			else if(o2 - o1 < 0) return -1;
			else return 0;
		});


		boolean[] isCovered = new boolean[RRSet.size()];

		// Number of has been covered sets.
		int[] secondCov = new int[numOfNodes];
		Arrays.fill(secondCov, 0);
		int coverage = 0;
		List<Integer> calList = new ArrayList<>();

		double maxInf = numOfNodes;

		while(!(B < minCost + 1e-6 || covQueue.isEmpty())) {
			double maxCovPerCost = -1.0;
			double maxNextCovPerCost = -1.0;
			int maxVertex = -1;
			calList.clear();

			while(!covQueue.isEmpty() && nodeEff[covQueue.first()] > maxCovPerCost) {
				int node = covQueue.dequeue();

				double covPCost = (double)(firstCov[node] - secondCov[node]) / cost[node];
				nodeEff[node] = covPCost;
				calList.add(node);
				if(cost[node] <= B) {
					if(covPCost > maxCovPerCost) {
						maxCovPerCost = covPCost;
						maxVertex = node;
					}
                }
                if(covPCost > maxNextCovPerCost) {
                    maxNextCovPerCost = covPCost;
                }
            }
			if(maxVertex == -1) break;

			for(Integer e:calList) {
				if(e != maxVertex) {
					covQueue.enqueue(e);
				}
			}

			double curInf = maxNextCovPerCost * budget;
			if(maxInf > curInf + coverage){
				maxInf = curInf + coverage;
			}

			seed.add(maxVertex);
			coverage += (int) Math.round(cost[maxVertex] * maxCovPerCost);
			B -= cost[maxVertex];

			for (int i:setIndex.get(maxVertex)){
				if(isCovered[i]){
					continue;
				}
				Vertex[] verSet = RRSet.get(i);
				for(Vertex u:verSet) {
					secondCov[u.id]++;
				}
				isCovered[i] = true;
			}
		}

		maxInf = maxInf * (1 - 1 / Math.E);
		return Math.min(maxInf, coverage);
	}

}
