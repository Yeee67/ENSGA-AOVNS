package cc.c3q.algo.evolve.fms.svc;

import java.text.SimpleDateFormat;
import java.util.*;

import cc.c3q.algo.evolve.fms.assemble.svc.AbPartTimetable;
import cc.c3q.algo.evolve.fms.bean.*;
import org.jgap.Configuration;
import org.jgap.Gene;
import org.jgap.IChromosome;
import org.jgap.InvalidConfigurationException;

import cc.c3q.algo.evolve.fms.genesvc.FixedArrayShortGene;
import cc.c3q.algo.evolve.fms.genesvc.FixedShortGeneImpl;
import cc.c3q.thread.queue.QueueManager;
import cc.c3q.thread.queue.ThreadQueueBuffer;

public class FMSGeneTool
{
	public final List<FMSMission> missions;
	public final WorkerManager workerManager;
	public final DeviceManager deviceManager;
	public final PartManager partManager;
	public final QueueManager<ThreadQueueBuffer> threadManager;
	
	public long offset = 0;						//动态重调度相关-废弃
	public List<FMSTasktable> record = null;	//动态重调度相关-废弃
	
	public final PartTimetable pTimetable;
	protected final short[] defaultGeneArr;

	public FMSGeneTool(final DeviceManager manager, final List<FMSMission> missions) throws IllegalArgumentException
	{
		this(null, manager, missions);
	}
	public FMSGeneTool(final WorkerManager wmanager, final DeviceManager manager, final List<FMSMission> missions) throws IllegalArgumentException
	{
		PartManager pManager = new PartManager(missions);
		
		this.missions = missions;
		this.pTimetable = new AbPartTimetable(pManager, manager, wmanager);
		this.partManager = this.pTimetable.manager;
		this.deviceManager = this.pTimetable.dTimetable.getManager();
		this.workerManager = this.pTimetable.dTimetable.getWorkerTimetable().manager;
		
		this.defaultGeneArr = this.calculateDefaultGenes();
		
		this.threadManager = new QueueManager<ThreadQueueBuffer>();
		//this.threadManager.setActiveThreadNum();
		this.threadManager.setActiveThreadNum(2);
		this.threadManager.setPause(false);
	}
	public short[] calculateDefaultGenes() throws IllegalArgumentException
	{
		int partCount = partManager.getPartCount();
		int mid = partManager.processCount;
		
		short[] arr = new short[3*mid];

		for(int i=0,p=0; i<partCount; i++) //i工件号
		{
			FMSOrder partInfo = partManager.getPartInfo(i);
			List<FMSProcess> processes = partInfo.processes;
			int count = processes.size(), st = partManager.getPartStartProcess(i);
			for(int j=st; j<count; j++)
			{
				int select = processes.get(j).operations.size()-1;

				if(select == -1) {
					String msg = "Equipment that produce " +partInfo.product+ " on process " +(j+1)+ " is not defined";
					throw new IllegalArgumentException(msg);
				}
				arr[j-st+p+mid*2] = (short) i;
				arr[j-st+p+mid] = (short) select;
				int mac =this.deviceManager.getDevice(processes.get(j).operations.get(select).i_device).workers.size()-1;
				if(mac == -1){
					String msg ="The Worker Who Equipment that produce " +partInfo.product+ " on process " +(j+1)+ " is not defined";
					throw new IllegalArgumentException(msg);
				}
				arr[j-st+p]=(short)mac;
			}
			p += count - st;
		}
		return arr;
	}
	public FixedArrayShortGene getDefaultGenes(Configuration conf) throws InvalidConfigurationException
	{
		FixedArrayShortGene gene = new FixedArrayShortGene(conf,defaultGeneArr.length);
		gene.setAllele(defaultGeneArr);
		return gene;
	}
	
	public void checkGene(final short[] gene)
	{
		final int mid = gene.length/3;
		int[] steps = new int[this.getPartCount()];
		for(int i=0; i<mid; i++)
		{
			short i_part = gene[2*mid+i];
			short i_operation = gene[i+mid];
			short i_worker = gene[i];
			int step = steps[i_part]++;
//			System.out.println("i_part= "+i_part+"，i_operation= "+i_operation+"，i_worker= "+i_worker+",step = "+step);
			step += partManager.getPartStartProcess(i_part);
			int deviceSize = this.getPartInfo(i_part).processes.get(step).operations.size();

			int workerSize = this.deviceManager.getDevice(this.getPartInfo(i_part).processes.get(step).operations.get(i_operation).i_device).workers.size();
			if(i_operation >= deviceSize||i_worker >= workerSize) {
				FMSOrder partInfo = this.getPartInfo(i_part);
				throw new IllegalStateException();
			}

		}
	}
	public Boolean checkGeneB(final short[] gene)
	{
		final int mid = gene.length/3;
		int[] steps = new int[this.getPartCount()];
		for(int i=0; i<mid; i++)
		{
			short i_part = gene[2*mid+i];
			short i_operation = gene[i+mid];
			short i_worker = gene[i];
			int step = steps[i_part]++;
//			System.out.println("i_part= "+i_part+"，i_operation= "+i_operation+"，i_worker= "+i_worker+",step = "+step);
			step += partManager.getPartStartProcess(i_part);
			int deviceSize = this.getPartInfo(i_part).processes.get(step).operations.size();

			int workerSize = this.deviceManager.getDevice(this.getPartInfo(i_part).processes.get(step).operations.get(i_operation).i_device).workers.size();
			if(i_operation >= deviceSize||i_worker >= workerSize) {
				FMSOrder partInfo = this.getPartInfo(i_part);
				return  false;
			}

		}
		return true;
	}
	public int oG(int offset)
	{
		return offset + getProcessCount()*2;
	}
	public int mG(int offset)
	{
		return offset + getProcessCount();
	}
	public int wG(int offset)
	{
		return offset + 0;
	}

	public int getProcessCount()
	{
		return this.partManager.processCount;
	}
	public int getPartCount()
	{
		return this.partManager.getPartCount();
	}
	public int getPartIndex(final int i_part)
	{
		return this.partManager.getPartIndex(i_part);
	}
	public FMSOrder getPartInfo(final int i_part)
	{
		return this.partManager.getPartInfo(i_part);
	}

	public Map<Short, Set<Short>> getDependencyGraph(){return ((AbPartTimetable)pTimetable).aBGraph;}
	public IChromosome[] generateChromosomes(Configuration conf) throws InvalidConfigurationException
	{
		IChromosome sampleChromosome = conf.getSampleChromosome();
		int size = conf.getPopulationSize();
		IChromosome[] ret = new IChromosome[size];
		for(int i=0; i<size; i++)
		{
			ret[i] = (IChromosome) sampleChromosome.clone();
		}
		return ret;
	}
	
	public long calculateEDFGenes(final IChromosome chromosome, final int geneOperateIndex, final int i_start)
	{
		return calculateEDFGenes(this.pTimetable, chromosome, geneOperateIndex, i_start);
	}
	public static long calculateEDFGenes(final PartTimetable ptb, final IChromosome chromosome, final int geneOperateIndex, final int i_start)
	{
		getTotalTime(ptb, chromosome, geneOperateIndex-1);
		short[] genes = ((FixedShortGeneImpl)chromosome.getGene(geneOperateIndex)).mappingAllele();
		
		final int mid = genes.length/3;
		for(int i=0; i<i_start; i++)
		{
			int i_part = genes[i+mid*2];
			int i_operation = genes[i+mid];
			int i_worker = genes[i];
			ptb.executeOrder(i_part, i_operation,i_worker);
		}
		for(int i=i_start; i<mid; i++)
		{
			int i_part = genes[i+mid*2];
			int i_operation = ptb.findEarlyEndDevice(i_part);
//			int i_worker = ptb.findEarlyEndDevice(i_operation);
			//工人

			ptb.executeOrder(i_part, i_operation);

			genes[i] = (short) i_operation;
		}
		return ptb.getEndtime();
	}
	public long calculateFIFOGenes(final IChromosome chromosome, final int geneOperateIndex, final int i_start)
	{
		return calculateFIFOGenes(this.pTimetable, chromosome, geneOperateIndex, i_start);
	}
	public static long calculateFIFOGenes(final PartTimetable ptb, final IChromosome chromosome, final int geneOperateIndex, final int i_start)
	{
		getTotalTime(ptb, chromosome, geneOperateIndex-1);
		short[] genes = ((FixedShortGeneImpl)chromosome.getGene(geneOperateIndex)).mappingAllele();
		
		final int mid = genes.length/3;
		for(int i=0; i<i_start; i++)
		{
			int i_part = genes[i+mid*2];
			int i_operation = genes[i];
			ptb.executeOrder(i_part, i_operation);
		}
		for(int i=i_start; i<mid; i++)
		{
			int i_part = genes[i+mid*2];
			int i_operation = ptb.findEarlyStartDevice(i_part);
			ptb.executeOrder(i_part, i_operation);

			genes[i] = (short) i_operation;
		}
		return ptb.getEndtime();
	}
	
	public void printDecode(final IChromosome chromosome)
	{
		Gene[] gs = chromosome.getGenes();
		for(int k=0; k<gs.length; k++)
		{
			short[] genes = ((FixedShortGeneImpl)gs[k]).mappingAllele();
			final int mid = genes.length/3;
			int[] step = new int[this.getPartCount()];
			for(int i=mid*2; i<genes.length; i++)
			{
				short orderNumber = genes[i];
				short resourceNumber = genes[i-mid];
				short workerNumber = genes[i-2*mid];
				int st = step[orderNumber]++;
				
				FMSOrder partInfo = this.getPartInfo(orderNumber);
				FMSOperation operation = partInfo.processes.get(st).operations.get(resourceNumber);
				FMSResource device = deviceManager.getDevice(operation.i_device);
				FMSWorker worker = workerManager.getWorker(workerNumber);

				System.out.println(worker+"加工"+(1+i-mid)+"\t\t"+partInfo.product+"\t\t的第"+(1+st)+"道工序使用\t"+device.name);
			}
		}
	}
	
	public long getTotalTime(final IChromosome chromosome)
	{
		return getTotalTime(chromosome, chromosome.getGenes().length-1);
	}
	public long getTotalTime(final IChromosome chromosome, final int geneOperateIndex)
	{
		return getTotalTime(this.pTimetable, chromosome, geneOperateIndex);
	}

	public static long getTotalTime(final PartTimetable ptb, final IChromosome chromosome, final int geneOperateIndex)
	{
		ptb.reset();
		Gene[] gs = chromosome.getGenes();
		for(int k=0; k<=geneOperateIndex; k++)
		{
			short[] genes = ((FixedShortGeneImpl)gs[k]).mappingAllele();
			final int mid = genes.length/3;
			for(int i=0; i<mid; i++)
			{
				int i_part = genes[i+2*mid];
				int i_operation = genes[i+mid];
				int i_worker=genes[i];
				ptb.executeOrder(i_part, i_operation,i_worker);
			}
		}
		return ptb.getEndtime();
	}

	
	public FMSTasktable[] getTasktable(final IChromosome chromosome)
	{
		PartTimetable ptb = this.pTimetable.reset();
		
		FMSResource[] devices = ptb.getDeviceManager().getDevice();
		FMSWorker[] workers =ptb.dTimetable.getWorkerTimetable().manager.getWorker();
		ArrayList<FMSTasktable> ret = new ArrayList<FMSTasktable>(ptb.manager.processCount+devices.length+workers.length);
		if(this.record != null) for(FMSTasktable tb : this.record) ret.add(tb);
		//for(FMSResource device : devices)
		//{
		//	if(device.delay>0) ret.add(new FMSTasktable(device, null, null, -1, -1, -1, 0, device.delay));
		//}
		Gene[] gs = chromosome.getGenes();
		for(int k=0; k<gs.length; k++)
		{
			short[] genes = ((FixedShortGeneImpl)gs[k]).mappingAllele();
			final int mid = genes.length/3;
			
			for(int i=2*mid; i<genes.length; i++)
			{
				short workNumber=genes[i-2*mid];
				short resourceNumber = genes[i-mid];
				short partNumber = genes[i];



				int step = ptb.getPartStep(partNumber);
				int index = partManager.getPartIndex(partNumber);
				String name =  partManager.getPartName(partNumber);
				FMSOrder order = partManager.getPartInfo(partNumber);
				int total = order.processes.size();
				
				FMSOperation operation = ptb.executeOrder(partNumber, resourceNumber,workNumber);
				long endTime = ptb.getPartEndtime(partNumber) + offset;
				long startTime = endTime - operation.time;
				
				FMSResource device = deviceManager.getDevice(operation.i_device);
				FMSWorker worker =device.workers.get(workNumber);
				double workerFatigue = pTimetable.dTimetable.getWorkerTimetable().getWorkerFatigue(workerManager.getWorkerIndex(worker));

				ret.add(new FMSTasktable(worker,device, order, name, index, step, total, startTime, endTime,workerFatigue));
			}
		}
		FMSTasktable[] r = new FMSTasktable[ret.size()];
		return ret.toArray(r);
	}

	public void printTasktable(final IChromosome chromosome, final long startTime)
	{
		StringBuffer sb = new StringBuffer();
		printTasktable(chromosome, startTime, sb);
		
		System.out.print(sb);
	}
	public String printTasktable1(final IChromosome chromosome, final long startTime)
	{
		StringBuffer sb = new StringBuffer();
		printTasktable(chromosome, startTime, sb);
		String s =sb.toString();
		return s;
	}
	public void printTasktable(final IChromosome chromosome, final long startTime, StringBuffer sb)
	{
		FMSTasktable[] tb = this.getTasktable(chromosome);
		SimpleDateFormat sdf = new SimpleDateFormat("MM-dd HH:mm");
		for(int i=0; i<tb.length; i++)
		{
			String st = sdf.format(new Date(startTime + tb[i].startTime*1000*60));
			String ed = sdf.format(new Date(startTime + tb[i].endTime*1000*60));
			String product = tb[i].productName;
			String device = tb[i].deviceName;
			String worker =tb[i].workername;
//			int index = 1+tb[i].index;
			int step = 1+tb[i].step;

			sb.append(st).append('\t').append(ed).append('\t').append(worker).append("加工").append(product);
//			sb.append("的第").append(index).append("个产品").append(" 第").append(step).append("道工序使用\t").append(device);
			sb.append("的第").append(step).append("道工序使用\t").append(device);
			sb.append(" 疲劳值为: ").append(String.format("%.2f", tb[i].wf)); // 添加疲劳值
			sb.append('\n');
		}
	}
}


