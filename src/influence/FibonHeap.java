package influence;
import java.util.HashMap;
import java.util.Map;

public class FibonHeap<T extends Comparable<T>> {

    private int keyNum;

    private FibonNode<T> min;
    
    private int point;

    private final Map<Integer, FibonNode<T>> degreeNodes = new HashMap<Integer, FibonNode<T>>();

    public FibonHeap() {
    	keyNum = 0;
    	point = 0;
    }

    public void insert(T key) {
        FibonNode<T> node = new FibonNode<T>(key);
        push(node);
    }

    public boolean remove(FibonNode<T> node) {
    	if(node == min) {
    		popNode();
    		return true;
    	}
    	if (node.child != null) {
            addChildToRoot(node);
        }
    	FibonNode<T> parent = node.parent;
        if(parent == null) {
        	deleteInList(node);
        	keyNum--;
        	return true;
        }
        node.parent = null;
        if(node.left == node) {
        	parent.child = null;
        } else {
        	node.left.right = node.right;
        	node.right.left = node.left;
        	parent.child = node.right;
        }
        cascadingCut(parent);
        keyNum--;
    	return true;
    }

    public void push(FibonNode<T> node) {
        if(min == null){
            min = node;
            min.left = min;
            min.right = min;
        }
        else{
        	min.left.right = node;
            node.left = min.left;
            node.right = min;
            min.left = node;
            T minKey = min.key;
            if (node.key.compareTo(minKey) < 0) {
                min = node;
            }
        }
        keyNum += 1;
    }

    public T popNode() {
    	assert keyNum > 0;

        if (min.child != null) {
            addChildToRoot(min);
        }
        FibonNode<T> left = min.left;
        T minKeyT = min.key;
        if (left == min) {
            min = null;
        } else {
            deleteInList(min);
            min = left;
        }
        keyNum--;
        consolidate();
        assert min != null;
        return minKeyT;
    }

    private void consolidate() {
    	if(min == null) {
    		return;
    	}
    	degreeNodes.clear();
        FibonNode<T> current = min;
        FibonNode<T> left = min.left;
        FibonNode<T> right;
        while(min != null) {
        	if(current == left) {
        		min = null;
        	}
        	right = current.right;
        	deleteInList(current);
        	putDegreeNodes(current);
        	current = right;
        }
        
        for(FibonNode<T> node:degreeNodes.values()) {
        	if(node != null) {
        		keyNum--;
        		push(node);
        	}
        }
        assert min.left != min || min.child != null;
    }

    private void putDegreeNodes(FibonNode<T> node) {
        FibonNode<T> nodeInMap = degreeNodes.get(node.degree);
        if (nodeInMap == null) {
            degreeNodes.put(node.degree, node);
        } else {
        	degreeNodes.put(node.degree, null);
            if (node.key.compareTo(nodeInMap.key) < 0) {
                nodeInMap.left = nodeInMap;
                nodeInMap.right = nodeInMap;
                fibLink(node, nodeInMap);
            } else {
                node.left = node;
                node.right = node;
                fibLink(nodeInMap, node);
                node = nodeInMap;
            }
            putDegreeNodes(node);
        }
    }

    private void fibLink(FibonNode<T> parent, FibonNode<T> child) {
    	assert parent != child;
        if (parent.child == null) {
            parent.child = child;
            child.left = child;
            child.right = child;
        } else {
            insertCycle(parent.child, child);
        }
        child.parent = parent;
        parent.degree += 1;
        child.mark = false;
    }

    private void deleteInList(FibonNode<T> node) {
        FibonNode<T> left = node.left;
        FibonNode<T> right = node.right;
        left.right = right;
        right.left = left;
    }

    private void insertCycle(FibonNode<T> target, FibonNode<T> node) {
        FibonNode<T> left = target.left;
        left.right = node;
        node.left = left;
        node.right = target;
        target.left = node;
    }

    private void addChildToRoot(FibonNode<T> node) {
        FibonNode<T> Child = node.child;
        if (Child == null) {
            return;
        }
        do {
            FibonNode<T> right = Child.right;
            cutAndMeld(Child);
            Child = right;

        } while (Child != node.child);
        node.child = null;
        assert min.left != min;
    }

    private void cutAndMeld(FibonNode<T> target){
        target.parent = null;
        min.left.right = target;
        target.left = min.left;
        target.right = min;
        min.left = target;
        target.mark = false;
        assert min.left != min;
    }

    private void cascadingCut(FibonNode<T> target){
        if(target == null) {
            return;
        }
        FibonNode<T> parent = target.parent;
        if(parent == null){
            target.mark = false;
            return;
        }
        target.degree--;
        if(!target.mark){
            target.mark = true;
        } else {
            if(target.left == target) {
        	    parent.child = null;
            } else {
        	    target.left.right = target.right;
        	    target.right.left = target.left;
        	    parent.child = target.right;
            }
            cutAndMeld(target);
            cascadingCut(parent);
        }
        assert min.left != min;
    }

    public void decrease(FibonNode<T> target, T key){
        FibonNode<T> parent = target.parent;
        assert target.key.compareTo(key) > 0;
        target.key = key;
        if(parent == null){
            if(key.compareTo(min.key) < 0){
                min = target;
            }
            return;
        }
        if(parent.key.compareTo(key) < 0){
            return;
        }
        target.parent = null;
        if(target.left == target) {
        	parent.child = null;
        } else {
        	target.left.right = target.right;
        	target.right.left = target.left;
        	parent.child = target.right;
        }
        keyNum--;
    	push(target);
    	target.mark = false;
        cascadingCut(parent);
        assert min.left != min;
    }

    public void increase(FibonNode<T> target, T key) {
        assert target.key.compareTo(key) < 0;
        target.key = key;
        if(target.child != null) {
        	addChildToRoot(target);
        }
        FibonNode<T> parent = target.parent;
        if(parent == null) {
        	return;
        }
        target.parent = null;
        if(target.left == target) {
        	parent.child = null;
        } else {
        	target.left.right = target.right;
        	target.right.left = target.left;
        	parent.child = target.right;
        }
        cutAndMeld(target);
        cascadingCut(parent);
        assert min.left != min;
    }

    public void changeKey(FibonNode<T> target, T key) {
    	if(target == null) return;
    	if(target.key.compareTo(key) < 0) {
    		increase(target, key);
    	}
    	else if(target.key.compareTo(key) > 0) {
    		decrease(target, key);
    	}
    }

    public boolean isEmpty() {
    	return keyNum <= 0;
    }
    
    public void printList(FibonNode<T> node) {
    	if(node == null) {
    		return;
    	}
    	FibonNode<T> right = node;
    	StringBuffer linkList = new StringBuffer();
    	do {
    		linkList.append(right+"->");
    		right = right.right;
    	} while(right != node);
    	System.out.println(linkList);
    }
}
