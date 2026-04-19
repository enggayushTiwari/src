package SMOACO;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.cloudbus.cloudsim.Cloudlet;
import org.cloudbus.cloudsim.CloudletSchedulerSpaceShared;
import org.cloudbus.cloudsim.Datacenter;
import org.cloudbus.cloudsim.Log;
import org.cloudbus.cloudsim.UtilizationModel;
import org.cloudbus.cloudsim.UtilizationModelFull;
import org.cloudbus.cloudsim.Vm;
import org.cloudbus.cloudsim.core.CloudSim;

import utils.Constants;
import utils.DatacenterCreator;
import utils.GenerateMatrices;

public class SMOACO_Pareto_Scheduler {

    private static List<Cloudlet> cloudletList;
    private static List<Vm> vmList;
    private static Datacenter[] datacenter;

    private static double[][] execMatrix;
    private static double[][] commMatrix;
    private static double[][] deadlineMatrix;
    private static double[] powerMatrix;

    private static Random random = new Random(12345);

    static class Solution {
        int[] assignment; // task -> vm index
        double makespan;
        double energy;
        int slaViolations;

        Solution(int tasks) {
            assignment = new int[tasks];
        }
    }

    public static void main(String[] args) {
        System.out.println("Starting SMO-ACO-Pareto Scheduler...");

        new GenerateMatrices();
        execMatrix = GenerateMatrices.getExecMatrix();
        commMatrix = GenerateMatrices.getCommMatrix();
        deadlineMatrix = GenerateMatrices.getDeadlineMatrix();
        powerMatrix = GenerateMatrices.getPowerMatrix();

        try {
            int num_user = 1;
            Calendar calendar = Calendar.getInstance();
            boolean trace_flag = false;

            CloudSim.init(num_user, calendar, trace_flag);

            datacenter = new Datacenter[Constants.NO_OF_DATA_CENTERS];
            for (int i = 0; i < Constants.NO_OF_DATA_CENTERS; i++) {
                datacenter[i] = DatacenterCreator.createDatacenter("Datacenter_" + i);
            }

            SMOACODatacenterBroker broker = new SMOACODatacenterBroker("Broker_0", 37, 1, 2, 1, 2, 0.05);
            int brokerId = broker.getId();

            vmList = createVM(brokerId, Constants.NO_OF_DATA_CENTERS);
            cloudletList = createCloudlet(brokerId, Constants.NO_OF_TASKS, 0);

            broker.submitVmList(vmList);
            broker.submitCloudletList(cloudletList);

            Map<Integer, Integer> best = runHybridPareto(5, 100);

            CloudSim.startSimulation();
            List<Cloudlet> newList = broker.getCloudletReceivedList();
            CloudSim.stopSimulation();

            printCloudletList(newList);
            System.out.println("Held choice map: " + best);

        } catch (Exception e) {
            e.printStackTrace();
            Log.printLine("The simulation has been terminated due to an unexpected error");
        }
    }

    private static Map<Integer, Integer> runHybridPareto(int runs, int iterations) {
        List<Solution> globalArchive = new ArrayList<>();

        for (int run = 1; run <= runs; run++) {
            Solution current = generateInitialSolution();
            updateArchive(globalArchive, current);

            for (int iter = 0; iter < iterations; iter++) {
                Solution candidate = constructSolution(current.assignment);
                candidate = localSearch(candidate);
                updateArchive(globalArchive, candidate);
                if (isDominates(candidate, current)) {
                    current = candidate;
                }

                if (iter % 20 == 0) {
                    // partial evaporate and random injection
                    current = randomRestart(current);
                }
            }

            System.out.printf("[Run %d] archive size=%d best makespan=%.3f energy=%.2f sla=%d\n",
                    run, globalArchive.size(), globalArchive.get(0).makespan,
                    globalArchive.get(0).energy, globalArchive.get(0).slaViolations);
        }

        if (globalArchive.isEmpty()) {
            return new HashMap<>();
        }

        Solution best = selectParetoBest(globalArchive);
        Map<Integer, Integer> map = new HashMap<>();
        for (int i = 0; i < best.assignment.length; i++) {
            map.put(i, best.assignment[i]);
        }
        return map;
    }

    private static Solution generateInitialSolution() {
        Solution s = new Solution(Constants.NO_OF_TASKS);
        for (int t = 0; t < Constants.NO_OF_TASKS; t++) {
            s.assignment[t] = random.nextInt(Constants.NO_OF_DATA_CENTERS);
        }
        evaluateSolution(s);
        return s;
    }

    private static Solution constructSolution(int[] parent) {
        Solution s = new Solution(Constants.NO_OF_TASKS);
        double alpha = 1.0;
        double beta = 1.0;

        for (int t = 0; t < Constants.NO_OF_TASKS; t++) {
            double totalWeight = 0;
            double[] weights = new double[Constants.NO_OF_DATA_CENTERS];
            for (int v = 0; v < Constants.NO_OF_DATA_CENTERS; v++) {
                double exec = execMatrix[t][v];
                double comm = commMatrix[t][v];
                double heuristic = 1.0 / (exec + comm + 1e-6);
                double pheromone = 1.0; // simple constant for baseline
                weights[v] = Math.pow(pheromone, alpha) * Math.pow(heuristic, beta);
                totalWeight += weights[v];
            }
            if (totalWeight == 0) totalWeight = 1;
            double r = random.nextDouble() * totalWeight;
            double sum = 0;
            int chosen = 0;
            for (int v = 0; v < Constants.NO_OF_DATA_CENTERS; v++) {
                sum += weights[v];
                if (r <= sum) {
                    chosen = v;
                    break;
                }
            }
            s.assignment[t] = chosen;
        }
        evaluateSolution(s);
        return s;
    }

    private static Solution localSearch(Solution s) {
        Solution best = copySolution(s);
        for (int t = 0; t < Constants.NO_OF_TASKS; t++) {
            for (int v = 0; v < Constants.NO_OF_DATA_CENTERS; v++) {
                if (s.assignment[t] == v) continue;
                Solution neighbor = copySolution(s);
                neighbor.assignment[t] = v;
                evaluateSolution(neighbor);
                if (isDominates(neighbor, best)) {
                    best = neighbor;
                }
            }
        }
        return best;
    }

    private static Solution randomRestart(Solution s) {
        if (random.nextDouble() < 0.1) {
            Solution n = generateInitialSolution();
            if (isDominates(n, s)) return n;
        }
        return s;
    }

    private static boolean isDominates(Solution a, Solution b) {
        return (a.makespan <= b.makespan && a.energy <= b.energy && a.slaViolations <= b.slaViolations)
                && (a.makespan < b.makespan || a.energy < b.energy || a.slaViolations < b.slaViolations);
    }

    private static void updateArchive(List<Solution> archive, Solution candidate) {
        // Remove dominated solutions.
        archive.removeIf(s -> isDominates(candidate, s));
        // add candidate if not dominated by existing
        boolean dominated = false;
        for (Solution s : archive) {
            if (isDominates(s, candidate)) {
                dominated = true;
                break;
            }
        }
        if (!dominated) {
            archive.add(copySolution(candidate));
        }
    }

    private static Solution selectParetoBest(List<Solution> archive) {
        Solution best = archive.get(0);
        for (Solution s : archive) {
            if (s.makespan < best.makespan) {
                best = s;
            }
        }
        return best;
    }

    private static void evaluateSolution(Solution s) {
        s.makespan = 0;
        double[] vmTime = new double[Constants.NO_OF_DATA_CENTERS];
        s.energy = 0;
        s.slaViolations = 0;

        for (int t = 0; t < Constants.NO_OF_TASKS; t++) {
            int v = s.assignment[t];
            double exec = execMatrix[t][v];
            double comm = commMatrix[t][v];
            double runtime = exec + comm;
            vmTime[v] += runtime;
            s.slaViolations += runtime > deadlineMatrix[t][v] ? 1 : 0;
        }

        for (int v = 0; v < Constants.NO_OF_DATA_CENTERS; v++) {
            s.makespan = Math.max(s.makespan, vmTime[v]);
            s.energy += vmTime[v] * powerMatrix[v];
        }
    }

    private static Solution copySolution(Solution s) {
        Solution copy = new Solution(s.assignment.length);
        System.arraycopy(s.assignment, 0, copy.assignment, 0, s.assignment.length);
        copy.makespan = s.makespan;
        copy.energy = s.energy;
        copy.slaViolations = s.slaViolations;
        return copy;
    }

    private static List<Vm> createVM(int userId, int vms) {
        LinkedList<Vm> list = new LinkedList<Vm>();
        long size = 10000;
        int pesNumber = 1;
        String vmm = "Xen";

        int[] ramOptions = {512, 1024, 2048};
        int[] mipsOptions = {250, 300, 350};
        int[] bwOptions = {1000, 1500, 2000};

        for (int i = 0; i < vms; i++) {
            int ram = ramOptions[i % ramOptions.length];
            int mips = mipsOptions[i % mipsOptions.length];
            int bw = bwOptions[i % bwOptions.length];
            Vm vm = new Vm(datacenter[i].getId(), userId, mips, pesNumber, ram, bw, size, vmm,
                    new CloudletSchedulerSpaceShared());
            list.add(vm);
        }
        return list;
    }

    private static List<Cloudlet> createCloudlet(int userId, int cloudlets, int idShift) {
        LinkedList<Cloudlet> list = new LinkedList<Cloudlet>();
        long fileSize = 300;
        long outputSize = 300;
        int pesNumber = 1;
        UtilizationModel utilizationModel = new UtilizationModelFull();
        Cloudlet[] cloudlet = new Cloudlet[cloudlets];

        for (int i = 0; i < cloudlets; i++) {
            int dcId = random.nextInt(Constants.NO_OF_DATA_CENTERS);
            long length = (long) (1e3 * (commMatrix[i][dcId] + execMatrix[i][dcId]));
            cloudlet[i] = new Cloudlet(idShift + i, length, pesNumber, fileSize, outputSize,
                    utilizationModel, utilizationModel, utilizationModel);
            cloudlet[i].setUserId(userId);
            cloudlet[i].setVmId(dcId + 2);
            list.add(cloudlet[i]);
        }
        return list;
    }

    private static void printCloudletList(List<Cloudlet> list) {
        int size = list.size();
        double cloudlet_max = 0;
        double cloudlet_min = Double.MAX_VALUE;
        double time_total = 0;

        for (int i = 0; i < size; i++) {
            Cloudlet cloudlet = list.get(i);
            double cloudlet_time = cloudlet.getFinishTime() - cloudlet.getExecStartTime();
            time_total += cloudlet_time;
            cloudlet_max = Math.max(cloudlet_max, cloudlet_time);
            cloudlet_min = Math.min(cloudlet_min, cloudlet_time);
        }

        double di = (cloudlet_max - cloudlet_min) / (time_total / size);
        System.out.printf("SMO-ACO-Pareto DI=%.4f makespan=%.4f\n", di, calcMakespan(list));
    }

    private static double calcMakespan(List<Cloudlet> list) {
        double makespan = 0;
        double[] vmTime = new double[Constants.NO_OF_DATA_CENTERS];
        for (int i = 0; i < list.size(); i++) {
            int dcId = list.get(i).getVmId() % Constants.NO_OF_DATA_CENTERS;
            vmTime[dcId] += execMatrix[i][dcId] + commMatrix[i][dcId];
            makespan = Math.max(makespan, vmTime[dcId]);
        }
        return makespan;
    }
}
