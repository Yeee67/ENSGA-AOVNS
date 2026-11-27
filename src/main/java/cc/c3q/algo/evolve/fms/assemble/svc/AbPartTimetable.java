package cc.c3q.algo.evolve.fms.assemble.svc;

import cc.c3q.algo.evolve.fms.bean.FMSOperation;
import cc.c3q.algo.evolve.fms.bean.FMSOrder;
import cc.c3q.algo.evolve.fms.bean.FMSProcess;
import cc.c3q.algo.evolve.fms.genesvc.FixedShortGeneImpl;
import cc.c3q.algo.evolve.fms.nsga.svc.NsgaPartTimetable;
import cc.c3q.algo.evolve.fms.svc.*;
import org.jgap.Gene;
import org.jgap.IChromosome;

import java.util.*;

public class AbPartTimetable extends NsgaPartTimetable {

    final HashMap <FMSOrder,Short> partids=new HashMap<>();
    public Map<Short, Set<Short>> aBGraph; // 存储工件依赖关系图

    public AbPartTimetable(PartManager manager, DeviceManager dmanager) {
        this(manager, dmanager, null);
    }
    public AbPartTimetable(PartManager manager, DeviceManager dmanager, WorkerManager wmanager) {
        super(manager, dmanager, wmanager);
        for(short i=0;i< this.manager.getPartCount();i++){
            partids.put(this.manager.getPartInfo(i),i);
        }
        buildDependencyGraph();
    }
    private void buildDependencyGraph() {
        aBGraph = new HashMap<>();
        for (short i = 0; i < manager.getPartCount(); i++) {
            FMSOrder order = manager.getPartInfo(i);
            for (FMSProcess process : order.processes) {
                if(!process.preJob.isEmpty()){
                    for (FMSOrder preJob : process.preJob) {
                        short preJobId = partids.get(preJob);
                        aBGraph.computeIfAbsent(i, k -> new HashSet<>()).add(preJobId);
                    }
                }

            }
        }
    }
    @Override
    public AbPartTimetable newInstance()
    {
        return new AbPartTimetable(manager, dTimetable.getManager(), dTimetable.getWorkerTimetable().manager);
    }
    @Override
    public AbPartTimetable reset()
    {
        super.reset();
        return this;
    }
    @Override
    public int findEarlyStartDevice(final int i_part){
        if(!checkPrejob(i_part)) throw new IllegalStateException("PreJob is not finished");
        return super.findEarlyStartDevice(i_part);
    }
    @Override
    public int findEarlyEndDevice(final int i_part){
        if(!checkPrejob(i_part)) {

            throw new IllegalStateException("PreJob is not finished");
        }

        return super.findEarlyEndDevice(i_part);
    }
    @Override
    public long calcOrder(final int i_part, final int i_operation)
    {
        return super.calcOrder(i_part, i_operation,-1);
    }
    @Override
    public long calcOrder(final int i_part, final int i_operation,final int i_avalWorker)
    {
        if(!checkPrejob(i_part)) throw new IllegalStateException("PreJob is not finished");
        return super.calcOrder(i_part, i_operation,i_avalWorker);
    }
    @Override
    public FMSOperation executeOrder(final int i_part, final int i_operation)
    {
        return super.executeOrder(i_part, i_operation,-1);
    }
    @Override
    public FMSOperation executeOrder(final int i_part, final int i_operation,final int i_avalWorker)
    {
        if(!checkPrejob(i_part)) throw new IllegalStateException("PreJob is not finished");
        return super.executeOrder(i_part, i_operation,i_avalWorker);
    }
    public boolean checkPrejob (final int i_part){
        int cstep = this.getPartStep(i_part);
        FMSProcess proc = manager.getPartInfo(i_part).processes.get(cstep);
        for(int i=0;i<proc.preJob.size();i++){
            FMSOrder preOrder=proc.preJob.get(i);
            int length=preOrder.processes.size();
            if(this.getPartStep(partids.get(preOrder))!=length) return false;
        }
        return true;
    }
    public boolean checkPrejob(short[] genes) {
        final int mid = genes.length/3;
        int[] finishedSteps = new int[manager.getPartCount()];
        for(int i = 2 * mid; i < genes.length; i++) {
            int i_part = genes[i];
            FMSProcess proc = manager.getPartInfo(i_part).processes.get(finishedSteps[i_part]);
            for(FMSOrder preOrder : proc.preJob){
                int prePartId = partids.get(preOrder);
                if (finishedSteps[prePartId] < preOrder.processes.size()) {
                    return false; }
            }
            finishedSteps[i_part]++;
        }
        return true;
    }
    public ArrayList<Integer> getNoPreJobPartIndices(short[] genes) {
        ArrayList<Integer> noPreJobParts = new ArrayList<>();
        for (int i = 0; i < genes.length / 3; i++) {
            int partId = genes[i];
            if (!aBGraph.containsKey(partId) || aBGraph.get(partId).isEmpty()) {
                noPreJobParts.add(i);
            }
        }
        return noPreJobParts;

    }
    public void repairGene(IChromosome chromosome){
        FixedShortGeneImpl a = (FixedShortGeneImpl) chromosome.getGene(0);
        short gene[] = a.mappingAllele();
        repairGene(gene);
    }

    public void repairGene(short gene[]) {
        final int segP = gene.length / 3, len = gene.length;
        int[] cstep = new int[manager.getPartCount()];

        for (int i = 2 * segP; i < len; i++) {
            int maxStep = 2 * segP;
            short gpart = gene[i];
            FMSProcess proc = manager.getPartInfo(gpart).processes.get(cstep[gpart]);

            for (int j = 0; j < proc.preJob.size(); j++) {
                FMSOrder preOrder = proc.preJob.get(j);
                int pid = partids.get(preOrder);
                for (int p = len- 1; p >= maxStep; p--)  if (pid == gene[p]) maxStep = p;
            }

            if (i < maxStep) {
                int shift = maxStep - i+1;
                short[] tempWorker = new short[shift];
                short[] tempMachine = new short[shift];
                short[] tempPart = new short[shift];
                System.arraycopy(gene, i - 2 * segP, tempWorker, 0, shift);
                System.arraycopy(gene, i - segP, tempMachine, 0, shift);
                System.arraycopy(gene, i, tempPart, 0, shift);

                int destWorker = i - 2 * segP;
                int destMachine = i - segP;
                int destPart = i;

                for (int k = 0; k < shift; k++) {
                    if (tempPart[k] != gpart){
                        gene[destWorker++] = tempWorker[k];
                        gene[destMachine++] = tempMachine[k];
                        gene[destPart++] = tempPart[k];
                    }
                }
                for (int k = 0; k < shift; k++){
                    if (tempPart[k] == gpart){
                    gene[destWorker++] = tempWorker[k];
                    gene[destMachine++] = tempMachine[k];
                    gene[destPart++] = tempPart[k];}
                }
                i--; // Decrement to re-evaluate
            } else {
                cstep[gpart]++;
            }
        }
    }

    @Override
    public long getPartReadyTime(final int i_part){
        long readyTime = super.getPartReadyTime(i_part);
        int cstep = processStep[i_part];
        List<FMSOrder> preJobs = manager.getPartInfo(i_part).processes.get(cstep).preJob;
        for(FMSOrder preJob : preJobs){
            short pid = partids.get(preJob);
            readyTime = Math.max(readyTime,super.getPartReadyTime(pid));
        }
        return readyTime;
    }
    //    public void repairGene(short gene[] ){ //.
//
//        final int segP = gene.length/3, len = gene.length;
//        int[] cstep = new int[manager.getPartCount()];
//        for(int i=2*segP;i<len;i++){
//            int maxStep = 2*segP;
//            short gpart = gene[i];
//            FMSProcess proc = manager.getPartInfo(gpart).processes.get(cstep[gpart]);
//            for(int j=0;j<proc.preJob.size();j++){
//                FMSOrder preOrder = proc.preJob.get(j);
//                int pid = partids.get(preOrder);
//                for(int p=len-1; p>=maxStep; p--) if(pid == gene[p]) maxStep = p;//找最后一个前置工件的位置
//            }
//            if(i < maxStep) {
//                short gmac = gene[i-segP];
//                short gworker = gene[i-2*segP];
//                System.arraycopy(gene, i+1-2*segP, gene, i-2*segP, maxStep-i);
//                System.arraycopy(gene, i+1-segP, gene, i-segP, maxStep-i);
//                System.arraycopy(gene, i+1, gene, i, maxStep-i);
//                gene[maxStep-2*segP] = gworker;
//                gene[maxStep-segP] = gmac;
//                gene[maxStep] = gpart;
//                i--;
//            } else {
//                cstep[gpart]++;
//            }
//        }
//    }
}
