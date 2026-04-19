package utils;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import org.cloudbus.cloudsim.Datacenter;
import org.cloudbus.cloudsim.DatacenterCharacteristics;
import org.cloudbus.cloudsim.Host;
import org.cloudbus.cloudsim.Pe;
import org.cloudbus.cloudsim.Storage;
import org.cloudbus.cloudsim.VmAllocationPolicySimple;
import org.cloudbus.cloudsim.VmSchedulerTimeShared;
import org.cloudbus.cloudsim.provisioners.BwProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.PeProvisionerSimple;
import org.cloudbus.cloudsim.provisioners.RamProvisionerSimple;

public class DatacenterCreator {

    public static Datacenter createDatacenter(String name) throws Exception {
        List<Host> hostList = new ArrayList<Host>();

        // Create Hosts
        List<Pe> peList = new ArrayList<Pe>();
        int mips = 1000;  // Million Instructions Per Second

        // 4 Processing Elements
        peList.add(new Pe(0, new PeProvisionerSimple(mips)));
        peList.add(new Pe(1, new PeProvisionerSimple(mips)));
        peList.add(new Pe(2, new PeProvisionerSimple(mips)));
        peList.add(new Pe(3, new PeProvisionerSimple(mips)));

        int hostId = 0;
        int ram = 2048;  // 2 GB RAM
        long storage = 1000000;  // 1 MB Storage
        long bw = 10000;  // 10 Gbps Bandwidth

        Host host = new Host(
            hostId,
            new RamProvisionerSimple(ram),
            new BwProvisionerSimple(bw),
            storage,
            peList,
            new VmSchedulerTimeShared(peList)
        );
        hostList.add(host);

        // Create DatacenterCharacteristics
        String arch = "x86";  // system architecture
        String os = "Linux";  // operating system
        String vmm = "Xen";  // virtual machine monitor
        double time_zone = 10.0;  // time zone this resource located
        double cost = 3.0;  // the cost of using processing in this resource
        double costPerMem = 0.05;  // the cost of using memory in this resource
        double costPerStorage = 0.001;  // the cost of using storage in this resource
        double costPerBw = 0.0;  // the cost of using bandwidth in this resource
        LinkedList<Storage> storageList = new LinkedList<Storage>();

        DatacenterCharacteristics characteristics = new DatacenterCharacteristics(
            arch, os, vmm, hostList, time_zone, cost, costPerMem,
            costPerStorage, costPerBw);

        return new Datacenter(name, characteristics, new VmAllocationPolicySimple(hostList), storageList, 0);
    }
}
