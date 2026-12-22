package influence;

import java.util.*;


import group.RandomWeightedSample;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import source.Clustering;
import source.Network;

public class LRRSampler extends Sampler {
	int maxT;
	int [] groupOfNode;
	int [] firstNeighborIndex;
    int [] neighbor;
    int [][] nodesPerGroup;
    static Random r = new Random();
	double[] lam;
    Set<Vertex> CNode;
    Vertex [] Node;
    Vertex [] Group;
    Map<Vertex, Vertex> graphP = new HashMap<>();
    Map<Vertex, Vertex> graphN = new HashMap<>();
    Map<Vertex, Integer> reverseTime = new HashMap<>();
	Map<Vertex, Integer> approveMap = new HashMap<>();
    Map<Vertex, Boolean> cptSelectState = new HashMap<>();
    static Set<Vertex> emptySet = new ObjectOpenHashSet<>();
    RandomWeightedSample rws;
    
	public LRRSampler(Clustering clustering, Network network, Set<Vertex> CNode,
			Vertex [] Node, Vertex [] Group, double[] lam){
		this.firstNeighborIndex = network.firstNeighborIndex;
		this.neighbor = network.neighbor;
		this.groupOfNode = clustering.getClusters();
		this.CNode = CNode;
		this.Node = Node;
		this.Group = Group;
		this.nodesPerGroup = clustering.getNodesPCluster();
		this.rws = RandomWeightedSample.getInstance();
		if(lam == null) {
			lam = new double[Node.length];
			Arrays.fill(lam, 1.0);
		}
		this.maxT = Node.length;
		this.lam = lam;
	}
	
	//for test
	public LRRSampler(Map<Vertex, Vertex> graphP, Map<Vertex, Vertex> graphN, 
			Set<Vertex> CNode, Vertex [] Node, Vertex [] Group, int[] groupOfNode, double[] lam) {
		this.graphP = graphP;
		this.graphN = graphN;
		this.CNode = CNode;
		this.Node = Node;
		this.Group = Group;
		this.groupOfNode = groupOfNode;
		if(lam == null) {
			lam = new double[Node.length];
			Arrays.fill(lam, 1.0);
		}
		this.lam = lam;
	}
	
	private LRRSampler() {
		
	}
	
	@Override
	public Sampler clone() {
		LRRSampler sampler = new LRRSampler();
		sampler.groupOfNode = this.groupOfNode;
		sampler.firstNeighborIndex = this.firstNeighborIndex;
		sampler.neighbor = this.neighbor;
		sampler.CNode = this.CNode;
		sampler.Node = this.Node;
		sampler.Group = this.Group;
		sampler.nodesPerGroup = this.nodesPerGroup;
		sampler.lam = this.lam;
		sampler.rws = RandomWeightedSample.getInstance();
		sampler.maxT = Node.length;
		return sampler;
	}

	public Vertex[] Sample() {
		Vertex v = Node[r.nextInt(Node.length)];
		Map<Vertex, Integer> R = new HashMap<>();
		int size = 0;
		graphP.clear();
		graphN.clear();
		reverseTime.clear();
		approveMap.clear();
		int tmax = 36;
		Vertex group = GroupOf(v);
		int tt = 36;
		if(group != null){
			tt = Time(tmax, group);
		}
		if(tt >= tmax) {
			Sample(tmax, v, R);
		} else {
			ReverseHashSet<Vertex> blockedSet = new ReverseHashSet<>();
			Map<Vertex, Integer> toBlockMap = BlockingSet(group, blockedSet, tt);
			reverseTime.clear();
			reverseTime.put(group, tmax);
			tmax = Time(tmax, v);
			Sample(tmax, v, R);
			capSet(R, toBlockMap);
		}
		for(Vertex x:R.keySet()) {
			if(isGroup(x)) continue;
			size++;
		}
		Vertex[] rs = new Vertex[size];
		int index = 0;
		for(Vertex x:R.keySet()) {
			if(isGroup(x)) continue;
			rs[index++] = x;
		}
		return rs;
	}
	
	//for test
	public Map<Vertex, Integer> LRSample(Vertex v) {
		Map<Vertex, Integer> R = new HashMap<>();
		reverseTime.clear();
		int tmax = Node.length;
		Vertex group = GroupOf(v);
		int tt = 0;
		if(group != null){
			tt = Time(tmax, group);
		}
		if(group != null && tt >= tmax) {
			Sample(tmax, v, R);
		} else if(group != null) {
			ReverseHashSet<Vertex> blockedSet = new ReverseHashSet<>();
			Map<Vertex, Integer> toBlockMap = BlockingSet(group, blockedSet, tt);
			reverseTime.clear();
			reverseTime.put(group, tmax);
			tmax = Time(tmax, v);
			Sample(tmax, v, R);
			capSet(R, toBlockMap);
		}
		return R;
	}
	
	public void Sample(int tmax, Vertex node, Map<Vertex, Integer> R) {
		Vertex v = node;
		Vertex group;
		while(v != null && 0 < tmax) {
			if(!isGroup(v)) {
				group = GroupOf(v);
				if(group != null && !R.containsKey(group)) {
					tmax = Time(tmax, group);
					Sample(tmax, group, R);
				}
			}
			
			if(coverable(R, v, tmax) && !CNode.contains(v)) {
				R.put(v, tmax);
				tmax = Time(tmax, v);
				v = getPrevVertex(v, true);
			} else {
				return;
			}
			tmax--;
		}
	}
	
	private int Time(int tmax, Vertex v) {
		if(tmax <= 1) return tmax;
		int t1;
		t1 = cptReverseTime2(v, tmax);
		if(t1 < 0) {
			return tmax;
		}
		return Math.min(t1, tmax);
	}
	
	private int cptReverseTime(Vertex v) {
		if(v == null) {return Node.length;}
		Integer rt;
		if((rt = reverseTime.get(v)) != null) {
			return rt;
		} else if(!isGroup(v) && CNode.contains(v)) {
			reverseTime.put(v, 0);
			return 0;
		}
		Vertex sNode;
		int t1, t2;
		if(isGroup(v)) {
			sNode = getPrevVertex(v, false);
			reverseTime.put(v, maxT);
			if(sNode == null) {
				t1 = maxT;
			} else {
				t1 = cptReverseTime(sNode);
			}
			
			reverseTime.put(v, t1 + 1);
			return t1 + 1;
		}
		sNode = getPrevVertex(v, false);
		
		reverseTime.put(v, maxT);
		if(sNode == null) {
			t1 = maxT;
		} else {
			t1 = cptReverseTime(sNode);
		}
		Vertex group = GroupOf(v);
		if(group != null){
			t2 = cptReverseTime(group);
			t1 = Math.min(t1 + 1, t2);
		}
		reverseTime.put(v, t1);
		return t1;
	}

	private int cptReverseTime2(Vertex v, int tmax) {
		if(v == null) {return Node.length;}
		Integer rt;
		if((rt = reverseTime.get(v)) != null) {
			if(rt >= 0 || tmax + rt < 0) {return rt;}
		} else if(!isGroup(v) && CNode.contains(v)) {
			reverseTime.put(v, 0);
			return 0;
		}
		if(tmax == 0) return -maxT;
		Vertex sNode;
		int t1;
		if(isGroup(v)) {
			sNode = getPrevVertex(v, false);
			reverseTime.put(v, maxT);
			if(sNode == null) {
				t1 = maxT;
			} else {
				t1 = cptReverseTime2(sNode, tmax - 1);
				if(t1 == -maxT) {
					t1 = -1;
					reverseTime.put(v, t1);
					return t1;
				} else if(t1 < 0) {
					t1 = t1 - 1;
					reverseTime.put(v, t1);
					return t1;
				}
			}
			t1 = t1 + 1;
			reverseTime.put(v, t1);
			return t1;
		}
		sNode = getPrevVertex(v, false);

		reverseTime.put(v, maxT);
		if(sNode == null) {
			t1 = maxT;
		} else {
			t1 = cptReverseTime2(sNode, tmax - 1);
			if(t1 == -maxT) {
				t1 = -1;
			} else if(t1 < 0) {
				t1 = t1 - 1;
			} else {
				t1 = t1 + 1;
			}
		}
		int t2 = maxT;
		Vertex group = GroupOf(v);
		if(group != null){
			t2 = cptReverseTime2(group, tmax);
		}
		if(t1 < 0 && t2 < 0) {
			t1 = Math.max(t1, t2);
		} else if (t1 < 0 && t2 > 0 && t2 < maxT) {
			t1 = t2;
		} else if (t2 < 0 && t1 >= maxT) {
			t1 = t2;
		} else if (t1 > 0 && t2 > 0) {
			t1 = Math.min(t1, t2);
		}
		reverseTime.put(v, t1);
		return t1;
	}
	
	private Map<Vertex, Integer> BlockingSet(Vertex v, ReverseHashSet<Vertex> blockedSet, int revTime) {
		Vertex group;
		Vertex curLastVertex;
		curLastVertex = blockedSet.getLast();
		Map<Vertex, Integer> R = new Object2IntOpenHashMap<>();
		Map<Vertex, Integer> timedR = new Object2IntOpenHashMap<>();
		Map<Vertex, Integer> candiMap = null;
		int groupRevTime = 0;
		while(0 < revTime && (candiMap == null || !candiMap.isEmpty())) {
			groupRevTime = -1;
			if((group = GroupOf(v)) != v && group != null) {
				groupRevTime = NegReachTime(group, blockedSet);
				if(groupRevTime != -1) {
					revTime = NegReachTime(v, blockedSet);
					if(revTime != -1) {
						if(candiMap == null) {
							candiMap = BlockingSet(group, blockedSet, groupRevTime);
						}else {
							Map<Vertex, Integer> tempMap = BlockingSet(group, blockedSet, groupRevTime);
							Iterator<Map.Entry<Vertex, Integer>> candiIte = candiMap.entrySet().iterator();
							while(candiIte.hasNext()) {
								Map.Entry<Vertex, Integer> e = candiIte.next();
								if(!tempMap.containsKey(e.getKey())) {
									candiIte.remove();
								}
							}
						}
					}else {
						v = group;
						revTime = groupRevTime;
					}
				}
			}
			
			blockSample(revTime, v, R, timedR, candiMap);
			blockedSet.add(v);
			v = getPrevVertex(v, false);
			revTime--;
		}
		
		if(isGroup(v)) {
			blockedSet.removeUntil(curLastVertex);
		}
		return R;
	}
	
	public void blockSample(int tmax, Vertex node, Map<Vertex, Integer> R, Map<Vertex, Integer> timedR, Map<Vertex, Integer> candiMap) {
		Vertex v = node;
		Vertex group;
		while(v != null && 0 < tmax) {
			if(!isGroup(v)) {
				group = GroupOf(v);
				if(group != null) {
					tmax = Time(tmax, group);
					Sample(tmax, group, R);
				}
			}
			
			if(!CNode.contains(v)) {
				Integer i = timedR.get(v);
				if(i == null) {
					R.put(v, tmax);
				} else if(i >= tmax) {
					return;
				}
				timedR.put(v, tmax);
				tmax = Time(tmax, v);
				v = getPrevVertex(v, true);
			} else {
				return;
			}
			tmax--;
		}
	}
	
	private Vertex GroupOf(Vertex v) {
		if(isGroup(v) || !groupApprove(v)) {
			return null;
		}
		return Group[groupOfNode[v.id]];
	}

	private boolean groupApprove(Vertex v) {
		Integer i = approveMap.get(v);
		if(i == null) {
			if(r.nextDouble() > lam[v.id]) {
				approveMap.put(v, 0);
				return false;
			} else {
				approveMap.put(v, 1);
				return true;
			}
		} else {
			return i == 1;
		}
	}
	
	//A = A cap B
	public void capSet(Map<Vertex, Integer> A, Map<Vertex, Integer> B) {
		if(B == null) {return;}
		if(B.isEmpty()) {A.clear();}
		Iterator<Map.Entry<Vertex, Integer>> iteA = A.entrySet().iterator();
		while(iteA.hasNext()) {
			Map.Entry<Vertex, Integer> entry = iteA.next();
			if(B.containsKey(entry.getKey())) {continue;}
			iteA.remove();
		}
	}

	// negative activated time
	private int NegReachTime(Vertex v, ReverseHashSet<Vertex> blockedSet) {
		Set<Vertex> R = new ObjectOpenHashSet<Vertex>();
		Queue<Vertex> Q = new LinkedList<Vertex>();
		Queue<Vertex> temp = new LinkedList<Vertex>();
		Q.add(v);
		int t = 0;
		Vertex group;
		while(!Q.isEmpty()) {
			Vertex i = Q.poll();
			if(!isGroup(i)) {
				group = GroupOf(i);
				if(group != null) {
					Q.add(group);
				}
			}
			if(blockedSet.contains(i) || R.contains(i)) {continue;}
			if(CNode.contains(i)) {return t;}
			R.add(i);
			i = getPrevVertex(i, false);
			temp.add(i);
			if(Q.isEmpty()) {
				t++;
				Queue<Vertex> tmp = Q;
				Q = temp;
				temp = tmp;
			}
			maxT--;
		}
		return -1;
	}
	
	private boolean IsPSelect(Vertex node) {
		Boolean cptSelect = cptSelectState.get(node);
		if(cptSelect == null) {
			cptSelect = r.nextBoolean();
			cptSelectState.put(node, cptSelect);
		}
		return cptSelect;
	}
	
	private Vertex getPrevVertex(Vertex v, boolean positive) {
		Map<Vertex, Vertex> graph = positive ? graphP : graphN;
		int k, u;
		Vertex prev = graph.get(v);
		if(prev == null) {
			int id = v.id;
			if(isGroup(v)) {
				u = rws.randomNode(id);
			} else {
				int nEdges = getNEdges(id);
				if(nEdges == 0) return null;
				k = r.nextInt(nEdges);
				u = getNeighbor(id, k);
			}
			prev = Node[u];
			graph.put(v, prev);
		}
		return prev;
	}
	
	private boolean coverable(Map<Vertex, Integer> R, Vertex v, int t) {
		if(v == null) {return false;}
		Integer i = R.get(v);
		return i == null || i < t;
	}
	
	public boolean isGroup(Vertex x) {
		if(Node[x.id] == x) {
			return false;
		}
		else {
			return true;
		}
	}
	
    public int getNEdges(int node)
    {
        return firstNeighborIndex[node + 1] - firstNeighborIndex[node];
    }
    
    public int getNeighbor(int i, int j) {
    	return neighbor[firstNeighborIndex[i] + j];
    }
    
    static class ReverseHashSet<E> extends ObjectOpenHashSet<E> implements Set<E>{
    	LinkedList<E> insertList;
    	public ReverseHashSet() {
    		super();
    		insertList = new LinkedList<E>();
    	}
    	
    	public boolean addLast(E e) {
    		if(add(e)) {
    			insertList.addLast(e);
    			return true;
    		}
    		return false;
    	}
    	
    	public boolean removeLast() {
    		E e = insertList.getLast();
    		insertList.removeLast();
    		return remove(e);
    	}
    	
    	public void removeUntil(E e) {
    		while(insertList.getLast() != e) {
    			removeLast();
    		}
    	}
    	
    	public E getLast() {
    		if(insertList.size() > 0) {
    			return insertList.getLast();
    		}
    		return null;
    	}
    }
}
