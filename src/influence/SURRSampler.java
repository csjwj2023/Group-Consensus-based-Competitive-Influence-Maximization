package influence;

import java.util.Random;
import java.util.Set;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import source.Clustering;
import source.Network;

public class SURRSampler extends Sampler {
	int [] firstNeighborIndex;
    int [] neighbor;
    Random r = new Random();
    static int maxSetSize = 36;
    Set<Vertex> CNode;
    Vertex [] Node;

	public SURRSampler(Clustering clustering, Network network, Set<Vertex> CNode, Vertex [] Node){
		this.firstNeighborIndex = network.firstNeighborIndex;
		this.neighbor = network.neighbor;
		this.CNode = CNode;
		this.Node = Node;
	}
	
	private SURRSampler() {
		
	}
	
	@Override
	public Sampler clone() {
		SURRSampler sampler = new SURRSampler();
		sampler.firstNeighborIndex = this.firstNeighborIndex;
		sampler.neighbor = this.neighbor;
		sampler.CNode = this.CNode;
		sampler.Node = this.Node;
		return sampler;
	}
	
	@Override
	public Vertex[] Sample() {
		Vertex u;
		do {
			u = Node[r.nextInt(Node.length)];
		} while(CNode.contains(u));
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
		Vertex v = node;

		while(!R.contains(v) && !CNode.contains(v) && R.size() < maxSetSize) {
			R.add(v);
			int d = getNEdges(v.id);
			if(d == 0) break;
			int k = r.nextInt(d);
			int u = getNeighbor(v.id, k);
			v = Node[u];
		}
		return R;
	}
	
    public int getNEdges(int node)
    {
        return firstNeighborIndex[node + 1] - firstNeighborIndex[node];
    }
    
    public int getNeighbor(int i, int j) {
    	return neighbor[firstNeighborIndex[i] + j];
    }
}
