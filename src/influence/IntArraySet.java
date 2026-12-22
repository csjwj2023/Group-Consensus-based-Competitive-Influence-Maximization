package influence;

import java.util.Arrays;

public class IntArraySet{
    int size;
    int[] k;
    int maxSize;

    public IntArraySet(int maxSize) {
        this.maxSize = maxSize;
        k = new int[maxSize];
        size = 0;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size > 0;
    }

    public boolean contains(int o) {
        if(o >= maxSize || o < 0) return false;
        return k[o] == 1;
    }

    public int[] toArray() {
        int[] ret = new int[size];
        int index = 0;
        for (int i = 0; i < maxSize; i++) {
            if(k[i] == 1) {
                ret[index++] = i;
            }
        }
        return ret;
    }

    public boolean add(int o) {
        if(o >= maxSize || o < 0) return false;
        if(k[o] == 1) return false;
        k[o] = 1;
        size++;
        return true;
    }

    public boolean remove(int o) {
        if(o >= maxSize || o < 0 || size <= 0) return false;
        if(k[o] == 0) return false;
        k[o] = 0;
        size--;
        return true;
    }

    public void clear() {
        Arrays.fill(k, 0);
        size = 0;
    }

}
