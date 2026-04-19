package SMOACO;

import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

import org.cloudbus.cloudsim.Cloudlet;
import org.cloudbus.cloudsim.Vm;

import utils.Constants;
import utils.GenerateMatrices;
import utils.GetResults;

public class SMOACO {
	protected double Q;
	protected double alpha;
	protected double beta;
	protected double gamma;
	protected double rho;
	protected int m;
	protected Random r;
	protected Map<Integer, Integer> bestAllocation = new HashMap<>();
	protected Map<Integer, Integer> allocatedtasks = new HashMap<>();
	protected Map<Integer, Map<Integer, Double>> executionCosts = new HashMap<>();
	double[][] execTimeMatrix = GenerateMatrices.getExecMatrix();
	double[][] commTimeMatrix = GenerateMatrices.getCommMatrix();
	double bestMakespan = 10000000;
	Map<Integer, Map<Integer, Integer>> allAllocatedTasks = new HashMap<>();
	Map<Integer, Double[]> allAllocatedPheromones = new HashMap<>();
	Map<Integer, Double> allAllocatedMakespan = new HashMap<>();

	Map<Integer, Map<Integer, Double>> execTimes = new HashMap<>();
	Map<Integer, Double> globalPheromones = new HashMap<>();
	Map<Integer, Double> localPheromones = new HashMap<>(); // Local pheromones Map (groupid,pheromone map)
	Map<Integer, Double> bestLocalPheromones = new HashMap<>();
	Map<Integer, Double> cc = new HashMap<>(); // compuational capacity
	Map<Integer, Double> probab = new HashMap<>();
	Map<Integer, Double> eetTemp = new HashMap<>();
	Map<Integer, Double> lbfValues = new HashMap<>();
	Map<Integer, Double> eet = new HashMap<>();
	int updatecounterlimit = 10, updatecounter = 0;

	public Map<Integer, Integer> implement(List<Cloudlet> taskList, List<Vm> vmList, int tmax)
			throws FileNotFoundException {

		// Divide into subproblems
		Map<Integer, List<Cloudlet>> dividedtasks = Divide(taskList);
		int noGroups = dividedtasks.size();

		int tasks = taskList.size();
		int vms = vmList.size();

		System.out.println();

		// for each vm get execution time for the task
		for (int i = 0; i < tasks; i++) {
			Map<Integer, Double> x = new HashMap<>();
			for (int j = 0; j < vms; j++) {
				double t = getExecutionTime(vmList.get(j), taskList.get(i));
				x.put(j, t);
			}
			execTimes.put(i, x);
		}
		executionCosts.putAll(execTimes);

		// exectimes stores time to execute the task(key), vm(key2),
		// executiontime(value)

		for (int i = 0; i < vms; i++) {
			Vm vm = vmList.get(i);
			double Cc = vm.getNumberOfPes() * vm.getMips() + vm.getBw();
			cc.put(i, Cc);
		}

		// initialize global pheromones to 0. check difference.
		// globalPheromones = initializePheromone(cc); // Global Pheromone Values

		localPheromones = initializePheromone(cc);

		// max iterations
		for (int t = 1; t <= tmax; t++) {

			// LocalSearch //local Pheromone update //updatesolution in allocatedtasks
			for (int group = 0; group < noGroups; group++) {
				List<Cloudlet> dividedTaskList = dividedtasks.get(group);
				localLearning(dividedTaskList, vmList);
			}

			// Global Pheromone update
			// globalPheromoneUpdate();

			updatecounter++;

			double tempmakespan = calcTempMakespan();
			GetResults.listvalues.add(tempmakespan);
			if (bestMakespan > tempmakespan) {
				System.out.println(
						"Best update from " + (int) bestMakespan + " to: " + (int) tempmakespan + " at iter " + t);
				bestMakespan = tempmakespan;
				bestAllocation.putAll(allocatedtasks);
				bestLocalPheromones.putAll(localPheromones);
				updatecounter = 0;
			}

			allAllocatedMakespan.put(t, tempmakespan);
			Double[] templocalpheromones = new Double[localPheromones.size()];
			for (int k = 0; k < localPheromones.size(); k++) {
				templocalpheromones[k] = localPheromones.get(k);
			}
			allAllocatedPheromones.put(t, templocalpheromones);
			allAllocatedTasks.put(t, allocatedtasks);

			if (updatecounter == updatecounterlimit) {
				correctpheromones(t);
				updatecounter = 0;
			}

		}
		System.out.println();
		System.out.println(printAllocation(bestAllocation));
		System.out.println("Best Makespan Time is " + bestMakespan);
		return bestAllocation;
	}

	// reduce pheromone of maximum visited node
	private void correctpheromones(int iter) {

		double zeroOne = ThreadLocalRandom.current().nextDouble(0, 1);
		double minusOneToOne = ThreadLocalRandom.current().nextDouble(-1, 1);
		int randomSolutionIndex = -1;
		Map<Integer, Double> randomSolutionPheromones = new HashMap<>();

		while ((randomSolutionPheromones.isEmpty())) {
			randomSolutionIndex = ThreadLocalRandom.current().nextInt(1, iter - 1);
			// System.out.println("randomSolutionIndex =" + randomSolutionIndex );
			Double p[] = allAllocatedPheromones.get(randomSolutionIndex);
			for (int i = 0; i < p.length; i++) {
				randomSolutionPheromones.put(i, p[i]);
			}
		}
		// System.out.println("randompheromonemap and localpheromonemap same?
		// "+compareHashMap(randomSolutionPheromones,localPheromones));
		// System.out.println("bestpheromonemap and localpheromonemap same?
		// "+compareHashMap(bestLocalPheromones, localPheromones));
		for (int i = 0; i < localPheromones.size(); i++) {
			double value1 = zeroOne * (bestLocalPheromones.get(i) - localPheromones.get(i));
			double value2 = minusOneToOne * (randomSolutionPheromones.get(i) - localPheromones.get(i));
			double calcValue = localPheromones.get(i) + value1;// + value2;
			// System.out.println("calcBalue= " +calcValue);
			localPheromones.put(i, calcValue);
		}
	}

	private boolean compareHashMap(Map<Integer, Double> randomSolutionPheromones,
			Map<Integer, Double> localPheromones2) {
		boolean flag_same = true;
		for (int i = 0; i < randomSolutionPheromones.size(); i++) {
			if (randomSolutionPheromones.get(i) != localPheromones2.get(i)) {
				flag_same = false;
			}
		}
		return flag_same;
	}

	public double[] getRunTimesVM(Map<Integer, Integer> allocated) {
		double[] runtimesVM = new double[Constants.NO_OF_DATA_CENTERS];
		for (int i = 0; i < Constants.NO_OF_DATA_CENTERS; i++) {
			double totalTimeVM = 0;
			for (int j = 0; j < Constants.NO_OF_TASKS; j++) {
				if (i == allocated.get(j)) {
					totalTimeVM += execTimeMatrix[j][i] + commTimeMatrix[j][i];
				}
			}
			runtimesVM[i] = totalTimeVM;
		}
		return runtimesVM;
	}

	private void globalPheromoneUpdate() {

		int size = localPheromones.size();
		for (int index = 0; index < size; index++) {
			if (globalPheromones.get(index) > localPheromones.get(index)) {
				globalPheromones.put(index, globalPheromones.get(index) * (1 - rho) + rho);
			}
		}

	}

	public Map<Integer, List<Cloudlet>> Divide(List<Cloudlet> taskList) {
		Map<Integer, List<Cloudlet>> DividedTaskList = new HashMap<>();

		// ToDo create a random list divider
		// number of subproblems
		int groups = 5;
		int length = taskList.size();
		int extraelements = length % groups;

		int index = 0, loop = 0;
		int noElements = length / groups;
		for (int i = 0; i < groups; i++) {
			List<Cloudlet> tempList = new ArrayList<>();
			while (loop != noElements) {
				tempList.add(taskList.get(index));
				index++;
				loop++;
			}
			DividedTaskList.put(i, tempList);
			loop = 0;
		}
		if (extraelements != 0) {
			List<Cloudlet> tempList = new ArrayList<>();
			for (int i = 0; i < extraelements; i++) {
				tempList.add(taskList.get(index));
				index++;
			}
			DividedTaskList.put(groups, tempList);
		}
		return DividedTaskList;
	}

	public void localLearning(List<Cloudlet> tasks, List<Vm> vmList) {

		int vms = vmList.size();

		for (int i = 0; i < vms; i++)
			eet.put(i, 0.0);

		for (Cloudlet tasklet : tasks) {
			int task = tasklet.getCloudletId();

			for (int i = 0; i < vms; i++)
				eetTemp.put(i, eet.get(i) + execTimes.get(task).get(i));

			double total = 0;
			for (int i = 0; i < vms; i++) { // summed task execution time on all vms.
				total += eetTemp.get(i);
			}
			for (int i = 0; i < vms; i++) {
				// double value = total/eetTemp.get(i); //loadbalancing value
				lbfValues.put(i, total / eetTemp.get(i));
			}

			total = 0;
			for (int i = 0; i < vms; i++) {
				double p = Math.pow(localPheromones.get(i), alpha) * Math.pow(cc.get(i), beta)
						* Math.pow(lbfValues.get(i), gamma);

				probab.put(i, p);
				total += p;
			}
			for (int i = 0; i < vms; i++) {
				probab.put(i, probab.get(i) / total); // calculating probability
			}

			int[] votes = new int[vms];
			// get votes for which vm to choose for the task.
			for (int k = 0; k < m; k++) {
				double max = 0;
				int vmIndexChosen = vote(vms, probab);
				votes[vmIndexChosen]++;
			}

			int max_votes = 0;
			int opt_vm = 0;
			for (int i = 0; i < vms; i++) {
				if (max_votes < votes[i]) {
					max_votes = votes[i];
					allocatedtasks.put(task, i);
					opt_vm = i;
				}
			}

			eet.put(opt_vm, eet.get(opt_vm) + execTimes.get(task).get(opt_vm));
			double rand = ThreadLocalRandom.current().nextDouble(0, 3) / 10;
			localPheromones.put(opt_vm,
					localPheromones.get(opt_vm) * (1 - rho) + rand * (Q / execTimes.get(task).get(opt_vm)));
		}
	}

	public Double calcTempMakespan() {
		double makespan = 0;
		for (int i = 0; i < Constants.NO_OF_DATA_CENTERS; i++) {
			double totalTimeVM = 0;
			for (int j = 0; j < Constants.NO_OF_TASKS; j++) {
				if (i == allocatedtasks.get(j)) {
					totalTimeVM += execTimeMatrix[j][i] + commTimeMatrix[j][i];
				}
			}
			if (totalTimeVM > makespan) {
				makespan = totalTimeVM;
			}
		}
		return makespan;
	}

	public String printAllocation(Map<Integer, Integer> allocated) {
		String output = "";
		for (int i = 0; i < Constants.NO_OF_DATA_CENTERS; i++) {
			String tasks = "";
			int no_of_tasks = 0;
			for (int j = 0; j < Constants.NO_OF_TASKS; j++) {
				if (i == allocated.get(j)) {
					tasks += (tasks.isEmpty() ? "" : " ") + j;
					no_of_tasks++;
				}
			}
			if (tasks.isEmpty())
				output += "There is no tasks associated to Data Center " + i + "\n";
			else
				output += "There are " + no_of_tasks + " tasks associated to VM ID " + (i + 2) + " and they are "
						+ (tasks) + "\n";
		}
		return output;
	}

	protected int vote(int vms, Map<Integer, Double> probab) {
		int[] freq = new int[vms];
		int sum = 0;

		for (int i = 0; i < vms; i++) {
			freq[i] = (int) (probab.get(i) * 100000.0);
			sum += freq[i];
		}

		// Handle edge case where sum is 0 or negative
		if (sum <= 0) {
			return r.nextInt(vms);  // Return random VM if sum is invalid
		}

		int n = 1 + r.nextInt(sum);
		if (n <= freq[0]) {
			return 0;
		}

		for (int i = 0; i < vms - 1; i++) {
			freq[i + 1] += freq[i];
			if (n > freq[i] && n <= freq[i + 1]) {
				return i + 1;
			}
		}
		return 0;
	}

	public SMOACO(int m, double Q, double alpha, double beta, double gamma, double rho) {
		this.m = m;
		this.Q = Q;
		this.alpha = alpha;
		this.beta = beta;
		this.gamma = gamma;
		this.rho = rho;
		r = new Random();
	}

	protected Map<Integer, Double> initializePheromone(Map<Integer, Double> cc) {
		Map<Integer, Double> pheromones = new HashMap<>();

		for (int j = 0; j < cc.size(); j++) {
			pheromones.put(j, cc.get(j));
		}

		return pheromones;
	}

	protected double getExecutionTime(Vm VM, Cloudlet cloudlet) {
		return ((cloudlet.getCloudletLength() / 1000) * (VM.getNumberOfPes() * VM.getMips()));
	}
}
