package influence;

import java.util.Random;
import java.util.Set;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import source.Clustering;
import source.Network;

public class EasySampler extends Sampler {
	int [] firstNeighborIndex;
    int [] neighbor;
    static Random r = new Random();
    Vertex [] Node;
	int maxLength = 48;
    
	public EasySampler(Clustering clustering, Network network, Vertex [] Node){
		this.firstNeighborIndex = network.firstNeighborIndex;
		this.neighbor = network.neighbor;
		this.Node = Node;
	}
	
	private EasySampler() {
		
	}
	
	@Override
	public Sampler clone() {
		EasySampler sampler = new EasySampler();
		sampler.firstNeighborIndex = this.firstNeighborIndex;
		sampler.neighbor = this.neighbor;
		sampler.Node = this.Node;
		return sampler;
	}
	
	@Override
	public Vertex[] Sample() {
		Set<Vertex> R = new ObjectOpenHashSet<Vertex>(maxLength);
		Vertex v = Node[r.nextInt(Node.length)];
		while(!R.contains(v) && R.size() <= maxLength) {
			R.add(v);
			int d = getNEdges(v.id);
			if(d == 0) break;
			int k = r.nextInt(d);
			int u = getNeighbor(v.id, k);
			v = Node[u];
		}
		Vertex[] rs = new Vertex[R.size()];
		int index = 0;
		for(Vertex x:R) {
			rs[index++] = x;
		}
		return rs;
	}
	
    public int getNEdges(int node)
    {
        return firstNeighborIndex[node + 1] - firstNeighborIndex[node];
    }
    
    public int getNeighbor(int i, int j) {
    	return neighbor[firstNeighborIndex[i] + j];
    }
}
