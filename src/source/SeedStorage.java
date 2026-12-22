package source;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.Arrays;

public class SeedStorage {
    private static final String RESULT_DIR = "Results";

    public static void saveArrays(double[] budget, int[] cNodes, int[][] pNodes, String filename) throws IOException {
        if (budget.length != pNodes.length) {
            throw new IllegalArgumentException("The size of budget and pNodes is different");
        }

        createResultDir();
        Path filePath = getFilePath(filename);

        try (DataOutputStream dos = new DataOutputStream(
                new BufferedOutputStream(Files.newOutputStream(filePath)))) {

            writeDoubleArray(dos, budget);

            writeIntArray(dos, cNodes);

            write2DIntArray(dos, pNodes);
        }
    }

    public static Object[] readArrays(String filename) throws IOException {
        Path filePath = getFilePath(filename);
        try (DataInputStream dis = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(filePath)))) {

            double[] doubleArray = readDoubleArray(dis);
            int[] intArray = readIntArray(dis);
            int[][] int2DArray = read2DIntArray(dis, doubleArray.length);

            return new Object[]{doubleArray, intArray, int2DArray};
        }
    }

    private static void write2DIntArray(DataOutputStream dos, int[][] array2D) throws IOException {
        dos.writeInt(array2D.length);

        for (int[] row : array2D) {
            dos.writeInt(row.length);
            ByteBuffer byteBuffer = ByteBuffer.allocate(row.length * Integer.BYTES);
            IntBuffer intBuffer = byteBuffer.asIntBuffer();
            intBuffer.put(row);
            dos.write(byteBuffer.array());
        }
    }

    private static int[][] read2DIntArray(DataInputStream dis, int expectedRows) throws IOException {
        int rows = dis.readInt();

        if (rows != expectedRows) {
            throw new IOException("Error: Input lines(" + rows +
                    ") different from expected rows(" + expectedRows + ")");
        }

        int[][] result = new int[rows][];

        for (int i = 0; i < rows; i++) {
            int cols = dis.readInt();
            byte[] bytes = new byte[cols * Integer.BYTES];
            dis.readFully(bytes);
            IntBuffer intBuffer = ByteBuffer.wrap(bytes).asIntBuffer();
            int[] rowData = new int[cols];
            intBuffer.get(rowData);
            result[i] = rowData;
        }

        return result;
    }

    private static void writeDoubleArray(DataOutputStream dos, double[] array) throws IOException {
        dos.writeInt(array.length);
        ByteBuffer byteBuffer = ByteBuffer.allocate(array.length * Double.BYTES);
        DoubleBuffer doubleBuffer = byteBuffer.asDoubleBuffer();
        doubleBuffer.put(array);
        dos.write(byteBuffer.array());
    }

    private static double[] readDoubleArray(DataInputStream dis) throws IOException {
        int length = dis.readInt();
        byte[] bytes = new byte[length * Double.BYTES];
        dis.readFully(bytes);
        DoubleBuffer doubleBuffer = ByteBuffer.wrap(bytes).asDoubleBuffer();
        double[] array = new double[length];
        doubleBuffer.get(array);
        return array;
    }

    private static void writeIntArray(DataOutputStream dos, int[] array) throws IOException {
        dos.writeInt(array.length);
        ByteBuffer byteBuffer = ByteBuffer.allocate(array.length * Integer.BYTES);
        IntBuffer intBuffer = byteBuffer.asIntBuffer();
        intBuffer.put(array);
        dos.write(byteBuffer.array());
    }

    private static int[] readIntArray(DataInputStream dis) throws IOException {
        int length = dis.readInt();
        byte[] bytes = new byte[length * Integer.BYTES];
        dis.readFully(bytes);
        IntBuffer intBuffer = ByteBuffer.wrap(bytes).asIntBuffer();
        int[] array = new int[length];
        intBuffer.get(array);
        return array;
    }

    private static void createResultDir() throws IOException {
        Path dirPath = Paths.get(RESULT_DIR);
        if (!Files.exists(dirPath)) {
            Files.createDirectories(dirPath);
        }
    }

    private static Path getFilePath(String filename) {
        return Paths.get(RESULT_DIR, filename);
    }

    // Test
    public static void main(String[] args) {
        double[] doubleArray = {1.1, 2.2, 3.3};
        int[] intArray = {4, 5, 6, 7};
        int[][] int2DArray = {
                {1, 2},
                {3, 4, 5},
                {6}
        };

        try {
            saveArrays(doubleArray, intArray, int2DArray, "advanced_data.bin");

            Object[] loaded = readArrays("advanced_data.bin");

            double[] loadedDouble = (double[]) loaded[0];
            int[] loadedInt = (int[]) loaded[1];
            int[][] loaded2DInt = (int[][]) loaded[2];

            System.out.println("Double Array: " + Arrays.toString(loadedDouble));
            System.out.println("Int Array: " + Arrays.toString(loadedInt));
            System.out.println("2D Int Array:");
            for (int[] row : loaded2DInt) {
                System.out.println("  " + Arrays.toString(row));
            }

            System.out.println("Lines: " + (loadedDouble.length == loaded2DInt.length));
        } catch (IOException | IllegalArgumentException e) {
            e.printStackTrace();
        }
    }
}