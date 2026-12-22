package influence;

import java.util.*;

import group.RandomWeightedSample;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import source.Clustering;
import source.Network;

public class URRSampler extends Sampler {
	int [] groupOfNode;
	int [] firstNeighborIndex;
    int [] neighbor;
    int [][] nodesPerGroup;
	double[] lam;
    Random r = new Random();
    static int maxSetSize = 64;
    Set<Vertex> CNode;
    Vertex [] Node;
    Vertex [] Group;
    Map<Vertex, Vertex> graphP = new HashMap<>();
    Map<Vertex, Vertex> graphN = new HashMap<>();
	Map<Vertex, Integer> approveMap = new HashMap<>();
    Map<Vertex, Boolean> cptSelectState = new HashMap<>();
    RandomWeightedSample rws;


	public URRSampler(Clustering clustering, Network network, Set<Vertex> CNode,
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
		this.lam = lam;
	}
	
	private URRSampler() {
		
	}
	
	@Override
	public Sampler clone() {
		URRSampler sampler = new URRSampler();
		sampler.groupOfNode = this.groupOfNode;
		sampler.firstNeighborIndex = this.firstNeighborIndex;
		sampler.neighbor = this.neighbor;
		sampler.CNode = this.CNode;
		sampler.Node = this.Node;
		sampler.Group = this.Group;
		sampler.nodesPerGroup = this.nodesPerGroup;
		sampler.rws = RandomWeightedSample.getInstance();
		sampler.lam = lam;
		return sampler;
	}
	
	@Override
	public Vertex[] Sample() {
		Vertex u = Node[r.nextInt(Node.length)];
		graphP.clear();
		graphN.clear();
		approveMap.clear();
		Set<Vertex> R = Sample(u);
		Vertex[] rs = new Vertex[R.size()];
		int index = 0;
		for(Vertex x:R) {
			rs[index++] = x;
		}
		return rs;
	}
	
	public Set<Vertex> Sample(Vertex node) {
		Set<Vertex> R = new ObjectOpenHashSet<Vertex>();
		Queue<Vertex> Q = new LinkedList<Vertex>();
		Q.add(node);
		boolean block = false;
		Vertex PsourceNode;
		Vertex NsourceNode;
		Vertex group;
		while(!Q.isEmpty() && R.size() < maxSetSize) {
			Vertex i = Q.poll();
			block = false;
			group = GroupOf(i);
			if(group != null) {
				if(!graphP.containsKey(group)) {
					PsourceNode = Node[rws.randomNode(group.id)];
					graphP.put(group, PsourceNode);
					NsourceNode = Node[rws.randomNode(group.id)];
					graphN.put(group, NsourceNode);
					if(CNode.contains(NsourceNode) && isPSelect(i)) {
						if(!CNode.contains(PsourceNode)) {
							R.add(PsourceNode);
						}
					} else if(!R.contains(PsourceNode)) {
						Q.offer(PsourceNode);
					}
				}
				else {
					NsourceNode = graphN.get(group);
				}
				if(CNode.contains(NsourceNode)) {
					block = true;
				}
			}

			if(!CNode.contains(i)) {
				R.add(i);
				if(block) continue;
				int nEdges = getNEdges(i.id);
				if(nEdges == 0) {
					continue;
				}
				
				if((NsourceNode = graphN.get(i)) == null) {
					NsourceNode = getPreVertex(i);
					graphN.put(i, NsourceNode);
				}
				
				if((PsourceNode = graphP.get(i)) == null) {
					PsourceNode = getPreVertex(i);
					graphP.put(i, PsourceNode);
					if(!CNode.contains(NsourceNode)) {
						Q.offer(PsourceNode);
					}
					else if(!CNode.contains(PsourceNode) && isPSelect(i)) {
						R.add(PsourceNode);
					}
				}
			}
		}
		return R;
	}
	
	private boolean isPSelect(Vertex node) {
		Boolean cptSelect = cptSelectState.get(node);
		if(cptSelect == null) {
			cptSelect = r.nextBoolean();
			cptSelectState.put(node, cptSelect);
		}
		return cptSelect;
	}
	
	private Vertex getPreVertex(Vertex v) {
		int k = r.nextInt(getNEdges(v.id));
		int u = getNeighbor(v.id, k);
		return Node[u];
	}

	private Vertex GroupOf(Vertex v) {
		if(isGroup(v) || !groupApprove(v)) {
			return null;
		}
		return Group[groupOfNode[v.id]];
	}

	public boolean isGroup(Vertex x) {
		if(Node[x.id] == x) {
			return false;
		}
		else {
			return true;
		}
	}

	/**
	 * if node v accept the group consensus
	 */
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
	
    public int getNEdges(int node)
    {
        return firstNeighborIndex[node + 1] - firstNeighborIndex[node];
    }
    
    public int getNeighbor(int i, int j) {
    	return neighbor[firstNeighborIndex[i] + j];
    }
}
