package cc.c3q.algo.evolve.fms.svc;

import java.util.Arrays;

import cc.c3q.algo.evolve.fms.bean.FMSOperation;
import cc.c3q.algo.evolve.fms.bean.FMSOrder.Exist;
import cc.c3q.algo.evolve.fms.bean.FMSProcess;
import cc.c3q.algo.evolve.fms.bean.FMSWorker;

//零件加工时间表
public class PartTimetable
{
	public final PartManager manager;
	
	public final DeviceTimetableImpl dTimetable;
	protected final long[] timetable;  		//存放所有工件的完工时间
	protected final int[] processStep;		//记录每个零件下一步加工第几道工序
	protected final int[] lastDevice;		//记录每个零件上一工序选择的哪台设备

	protected PartTimetable(final PartManager manager, final DeviceManager dmanager)
	{
		this(manager, dmanager, null);
	}
	protected PartTimetable(final PartManager manager, final DeviceManager dmanager, final WorkerManager wmanager)
	{
		int partSize = manager.getPartCount();
		
		this.lastDevice = new int[partSize];
		this.processStep = new int[partSize];
		this.timetable = new long[partSize];
		this.manager = manager;
		if(dmanager.useInsert) {
			this.dTimetable = new DeviceTimetable(dmanager, wmanager);
		} else {
			this.dTimetable = new DeviceTimetable(dmanager, wmanager);
		}
		this.reset();
	}
	public PartTimetable newInstance()
	{
		return new PartTimetable(manager, dTimetable.getManager(), dTimetable.getWorkerTimetable().manager);
	}
	
	public DeviceManager getDeviceManager()
	{
		return this.dTimetable.getManager();
	}
	
	public PartTimetable reset()
	{
		int partSize = manager.getPartCount();
		for(int i=0; i<partSize; i++)
		{
			Exist exist = manager.getPartExist(i);
			timetable[i] = exist==null ? 0 : exist.delay;
			processStep[i] = exist==null ? 0 : exist.step;
		}
		Arrays.fill(lastDevice, -1);
		
		this.dTimetable.reset();
		return this;
	}
	
	public long getEndtime()
	{
		return this.dTimetable.getEndtime();
	}
	public double getWorkerFatigue()
	{
		return this.dTimetable.getWorkerTimetable().getMaxFatigue();
	}
	public double getWorkerMaxFatigue()
	{
		return this.dTimetable.getWorkerTimetable().getMaxFatigue();
	}
	public long getPartEndtime(final int i_part)
	{
		return timetable[i_part];
	}
	public int getPartStep(final int i_part)
	{
		return processStep[i_part];
	}
	public long getDeviceEndtime(final int i_device)
	{
		return this.dTimetable.getDeviceEndtime(i_device);
	}
	
	//使用最早能开始的设备
	public int findEarlyStartDevice(final int i_part)
	{
		long ctime = timetable[i_part];
		int cstep = processStep[i_part];
		FMSProcess proc = manager.getPartInfo(i_part).processes.get(cstep);
		
		long endtime = Long.MAX_VALUE;
		int i_operation = -1, size = proc.operations.size();
		for(int i=0; i<size; i++)
		{
			FMSOperation operation = proc.operations.get(i);
			long ed = dTimetable.getDeviceEndtime(operation.i_device);
			ctime += calcDeliverTime(i_part, operation.i_device);
			
			ed = Math.max(ctime, ed);
			if(ed < endtime) {endtime = ed; i_operation = i;}
		}
		if(i_operation == -1) throw new IllegalStateException("No Device to use");
		return i_operation;
	}
	//使用最早能完工的设备
	public int findEarlyEndDevice(final int i_part)
	{
		long ctime = timetable[i_part];
		int cstep = processStep[i_part];
		FMSProcess proc = manager.getPartInfo(i_part).processes.get(cstep);
		
		long endtime = Long.MAX_VALUE;
		int i_operation = -1, size = proc.operations.size();
		for(int i=0; i<size; i++)
		{
			FMSOperation operation = proc.operations.get(i);
			long ed = dTimetable.getDeviceEndtime(operation.i_device);
			ctime += calcDeliverTime(i_part, operation.i_device);
			
			ed = Math.max(ctime, ed) + operation.time;
			if(ed < endtime) {endtime = ed; i_operation = i;}
		}
		if(i_operation == -1) throw new IllegalStateException("No Device to use");
		return i_operation;
	}
//	public int findEarlyEndWorker(final int i_operation,final int i_part)
//	{
//		long ctime = timetable[i_part];
//		int cstep = processStep[i_part];
//		int i_device = manager.getPartInfo(i_part).processes.get(cstep).operations.get(i_operation).i_device;
//
//		long endtime = Long.MAX_VALUE;
//		int i_worker = -1, size = getDeviceManager().getSize();
//		for(int i=0; i<size; i++)
//		{
//			FMSOperation operation = proc.operations.get(i);
//			long ed = dTimetable.getDeviceEndtime(operation.i_device);
//			ctime += calcDeliverTime(i_part, operation.i_device);
//
//			ed = Math.max(ctime, ed) + operation.time;
//			if(ed < endtime) {endtime = ed; i_operation = i;}
//		}
//		if(i_operation == -1) throw new IllegalStateException("No Device to use");
//		return i_operation;
//	}
	
	public FMSOperation nextOperation(final int i_part, final int i_operation) //next表示当前需要执行的gen时间点
	{

		int cstep = processStep[i_part];
		FMSProcess process = manager.getPartInfo(i_part).processes.get(cstep);
//		System.out.println("当前工件号为"+ i_part+"  工序为"+cstep);
		return process.operations.get(i_operation);

	}

	public FMSOperation executeOrder(final int i_part, final int i_operation, final int i_avalWorker)
	{
		FMSOperation operation = nextOperation(i_part, i_operation);
		long ctime = getPartReadyTime(i_part) + calcDeliverTime(i_part, operation.i_device);

		FMSWorker worker =dTimetable.getWorkerTimetable().manager.getWorker(this.dTimetable.getRealWorker(i_avalWorker,operation.i_device));
		long endtime = this.dTimetable.use(i_avalWorker, operation.i_device, ctime, FatigueFeasibility.processTime(operation, worker));

		processStep[i_part]++;
		lastDevice[i_part] = operation.i_device;
		timetable[i_part] = endtime;
		return operation;
	}
	public FMSOperation executeOrder(final int i_part, final int i_operation)
	{
		return this.executeOrder(i_part, i_operation, -1);
	}
	public long getPartReadyTime(final int i_part){
		return timetable[i_part];
	}
	//返回模拟的完工时间
	public long calcOrder(final int i_part, final int i_operation, final int i_avalWorker)
	{
		FMSOperation operation = nextOperation(i_part, i_operation);
		long ctime = timetable[i_part] + calcDeliverTime(i_part, operation.i_device);
		FMSWorker worker =dTimetable.getWorkerTimetable().manager.getWorker(this.dTimetable.getRealWorker(i_avalWorker,operation.i_device));

		return this.dTimetable.calcTime(i_avalWorker, operation.i_device, ctime, FatigueFeasibility.processTime(operation, worker));
	}
	public long calcOrder(final int i_part, final int i_operation)
	{
		return this.calcOrder(i_part, i_operation, -1);
	}


	public long calcDeliverTime(final int i_part, final int i_device)
	{
		//动态调度时，订单初始运输时间的逻辑还需补充，现在是无运输时间
		int last_device = lastDevice[i_part];
		if(last_device == -1) return 0;

		return dTimetable.getManager().getDeliverTime(i_device, last_device);
	}
	
	public void printTime()
	{
		for(int i=0; i<timetable.length; i++) System.out.print(", "+timetable[i]);
		System.out.println();
		
		for(int i=0; i<processStep.length; i++) System.out.print(", "+processStep[i]);
		System.out.println();
	}
}
