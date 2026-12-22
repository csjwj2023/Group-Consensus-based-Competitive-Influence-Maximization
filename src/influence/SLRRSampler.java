package influence;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import source.Clustering;
import source.Network;

public class SLRRSampler extends Sampler {
	int [] firstNeighborIndex;
    int [] neighbor;
    static Random r = new Random();
    Set<Vertex> CNode;
    Vertex [] Node;
    Map<Vertex, Vertex> graphN = new HashMap<>();
    
    
	public SLRRSampler(Clustering clustering, Network network, Set<Vertex> CNode, Vertex [] Node){
		this.firstNeighborIndex = network.firstNeighborIndex;
		this.neighbor = network.neighbor;
		this.CNode = CNode;
		this.Node = Node;
	}
	
	private SLRRSampler() {
		
	}
	
	@Override
	public Sampler clone() {
		SLRRSampler sampler = new SLRRSampler();
		sampler.firstNeighborIndex = this.firstNeighborIndex;
		sampler.neighbor = this.neighbor;
		sampler.CNode = this.CNode;
		sampler.Node = this.Node;
		return sampler;
	}
	
	@Override
	public Vertex[] Sample() {
		Set<Vertex> R = new ObjectOpenHashSet<Vertex>();
		Vertex v;
		do {
			v = Node[r.nextInt(Node.length)];
		} while(CNode.contains(v));
		graphN.clear();
		int t = 0;
		int tmax = 32;
		Sample(t, tmax, v, R);
		Vertex[] rs = new Vertex[R.size()];
		int index = 0;
		for(Vertex x:R) {
			rs[index++] = x;
		}
		return rs;
	}
	
	public void Sample(int t, int tmax, Vertex node, Set<Vertex> R) {
		List<Vertex> Q = new ArrayList<Vertex>();
		Q.add(node);
		int k;
		int u;
		Vertex v = node;
		while(!R.contains(v) && !CNode.contains(v) && t < tmax) {
			t += 1;
			R.add(v);
			tmax = Time(t, tmax, v);
			int d = getNEdges(v.id);
			if(d == 0) break;
			k = r.nextInt(d);
			u = getNeighbor(v.id, k);
			v = Node[u];
		}
	}
	
	public int Time(int t, int tmax, Vertex v) {
		Set<Vertex> L = new ObjectOpenHashSet<Vertex>();
		Vertex sNode;
		int k;
		int u;
		while(!L.contains(v) && t < tmax) {
			if((sNode = graphN.get(v)) == null) {
				int d = getNEdges(v.id);
				if(d == 0) break;
				k = r.nextInt(d);
				u = getNeighbor(v.id, k);
				graphN.put(v, Node[u]);
				sNode = Node[u];
			}
			
			if(CNode.contains(sNode)) {
				tmax = t;
				return tmax;
			}
			L.add(v);
			v = sNode;
			t++;
		}
		return tmax;
	}
	
    public int getNEdges(int node)
    {
        return firstNeighborIndex[node + 1] - firstNeighborIndex[node];
    }
    
    public int getNeighbor(int i, int j) {
    	return neighbor[firstNeighborIndex[i] + j];
    }
}
