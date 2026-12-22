package group;

class Effectness<A, B extends Double> implements Comparable<Effectness<A, B>> {
	public A key;
    public B value;

    public Effectness(A a, B b) {
        key = a;
        value = b;
    }

    public void setKey(A key) {
		this.key = key;
	}

	public void setValue(B value) {
		this.value = value;
	}

	public A getKey() {
		return key;
	}

	public B getValue() {
		return value;
	}

	public String toString() {
        return "(" + key + ", " + value + ")";
    }
    
    public int compareTo(Effectness<A, B> eff) {
    	if((double)eff.value - (double)this.value > 0)
			return 1;
    	if((double)eff.value - (double)this.value < 0)
			return -1;
		return 0;
    }
}