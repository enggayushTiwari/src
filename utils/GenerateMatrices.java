package utils;

public class GenerateMatrices {
    private static double[][] execMatrix;
    private static double[][] commMatrix;
    private static double[][] deadlineMatrix;
    private static double[] powerMatrix;

    public GenerateMatrices() {
        // Generate execution and communication time matrices
        execMatrix = new double[Constants.NO_OF_TASKS][Constants.NO_OF_DATA_CENTERS];
        commMatrix = new double[Constants.NO_OF_TASKS][Constants.NO_OF_DATA_CENTERS];
        deadlineMatrix = new double[Constants.NO_OF_TASKS][Constants.NO_OF_DATA_CENTERS];
        powerMatrix = new double[Constants.NO_OF_DATA_CENTERS];

        // Generate random values for execution times (0.5 - 2.0 seconds) and comm times
        for (int i = 0; i < Constants.NO_OF_TASKS; i++) {
            for (int j = 0; j < Constants.NO_OF_DATA_CENTERS; j++) {
                execMatrix[i][j] = 0.5 + Math.random() * 1.5;  // 0.5 to 2.0
                commMatrix[i][j] = 0.1 + Math.random() * 0.4;  // 0.1 to 0.5
                double runtime = execMatrix[i][j] + commMatrix[i][j];
                // deadline has a relaxed factor (1.2x runtime)
                deadlineMatrix[i][j] = runtime * (1.1 + Math.random() * 0.4); // 1.1 to 1.5
            }
        }

        // power usage per datacenter (Watts)
        powerMatrix[0] = 120.0;
        powerMatrix[1] = 150.0;
        powerMatrix[2] = 180.0;
    }

    public static double[][] getExecMatrix() {
        return execMatrix;
    }

    public static double[][] getCommMatrix() {
        return commMatrix;
    }

    public static double[][] getDeadlineMatrix() {
        return deadlineMatrix;
    }

    public static double[] getPowerMatrix() {
        return powerMatrix;
    }
}
