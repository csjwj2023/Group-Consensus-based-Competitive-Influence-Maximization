package influence;

import java.util.Set;

import source.Clustering;
import source.Network;

public class GCLTSampler {

	public static Sampler get(Clustering clustering, Network network, Set<Vertex> CNode,
							  Vertex [] Node, Vertex [] Group, boolean isLR, double[] lam) {
		if(!isLR) {
			return new URRSampler(clustering, network, CNode, Node, Group, lam);
		}
		else  {
			return new LRRSampler(clustering, network, CNode, Node, Group, lam);
		}
    }
	
	
}
