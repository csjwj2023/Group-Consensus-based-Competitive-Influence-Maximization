package influence;


public abstract class Sampler implements Cloneable {

	public abstract Vertex[] Sample();
	
	public Sampler clone() {
        return null;
	}
	
}
