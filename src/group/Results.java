package group;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class Results {
    private static final String RESULT_DIR = "Results";
    public double[] headColumns;
    public String[] methods;
    private final String head;
    private final Map<String, double[][]> dataMap;

    public Results(String[] methods, double[] headColumns) {
        this.methods = methods;
        this.headColumns = headColumns;
        this.head = "Budget";
        dataMap = new HashMap<>();
    }

    public Results(String[] methods, double[] headColumns, String head) {
        this.methods = methods;
        this.headColumns = headColumns;
        this.head = head;
        dataMap = new HashMap<>();
    }

    public void add(String method, int budgetIdx, String fieldName, double value) {
        double[][] data = dataMap.computeIfAbsent(fieldName, k -> new double[methods.length][headColumns.length]);
        int index;
        if((index = findIndexOfMethod(method)) != -1) {
            data[index][budgetIdx] = value;
        }
    }

    private int findIndexOfMethod(String method) {
        for (int i = 0; i < methods.length; i++) {
            if(methods[i].equals(method)) return i;
        }
        return -1;
    }

    public void saveResult(String filename) throws IOException {
        int len = dataMap.size();
        double[][] results = new double[methods.length * len][];
        String[] newMethods = new String[methods.length * len];
        int i = 0;
        int j = 0;
        StringBuilder fieldNames = new StringBuilder();
        for (String fieldName : dataMap.keySet()) {
            double[][] data = dataMap.get(fieldName);
            for (; i - j < data.length; i++) {
                results[i] = data[i - j];
                newMethods[i] = methods[i - j] + "-" + fieldName;
            }
            fieldNames.append("_");
            fieldNames.append(fieldName);
            j = i;
        }
        SimpleDateFormat formatter = new SimpleDateFormat("(yyyy-MM-dd HH-mm)");
        String formattedDate = formatter.format(new Date());
        writeCsv(filename + fieldNames + formattedDate + ".csv", newMethods, headColumns, results);
    }

    public void writeCsv(String filename, String[] headers, double[] headColumns, double[][] columns) throws IOException {
        if (headers.length != columns.length) {
            throw new IllegalArgumentException("Error column sizes.");
        }
        int rowCount = columns[0].length;
        if (headColumns.length != rowCount) {
            throw new IllegalArgumentException("Error data lengths.");
        }
        for (double[] column : columns) {
            if (column.length != rowCount) {
                throw new IllegalArgumentException("Error data lengths.");
            }
        }

        Path dirPath = Paths.get(RESULT_DIR);
        if (!Files.exists(dirPath)) {
            Files.createDirectories(dirPath);
        }

        Path filePath = dirPath.resolve(filename);

        try (BufferedWriter writer = Files.newBufferedWriter(filePath)) {
            writer.write(escapeCsvRow(head, headers));
            writer.newLine();

            for (int i = 0; i < rowCount; i++) {
                double[] rowData = new double[columns.length + 1];
                rowData[0] = headColumns[i];
                for (int j = 1; j <= columns.length; j++) {
                    rowData[j] = columns[j-1][i];
                }
                writer.write(escapeCsvRow(rowData));
                writer.newLine();
            }
        }
        finally {
            System.out.println("Results are saved in " + filePath);
        }
    }

    private static String escapeCsvRow(double[] row) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < row.length; i++) {
            if (i > 0) sb.append(",");
            sb.append(row[i]);
        }
        return sb.toString();
    }

    private static String escapeCsvRow(String head, String[] row) {
        StringBuilder sb = new StringBuilder();
        sb.append(head);
        for (String s : row) {
            sb.append(",");
            sb.append(s);
        }
        return sb.toString();
    }

}
