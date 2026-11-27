package cc.c3q.algo.evolve.fms.nsga.svc;

import java.util.Arrays;

import cc.c3q.algo.evolve.fms.bean.FMSOperation;
import cc.c3q.algo.evolve.fms.bean.FMSResource;
import cc.c3q.algo.evolve.fms.bean.FMSWorker;
import cc.c3q.algo.evolve.fms.svc.DeviceManager;
import cc.c3q.algo.evolve.fms.svc.PartManager;
import cc.c3q.algo.evolve.fms.svc.PartTimetable;
import cc.c3q.algo.evolve.fms.svc.WorkerManager;

public class NsgaPartTimetable extends PartTimetable
{
	public static long deliverPower = 2;
	protected final long[] deliverEnergyTable;
	protected long totalDeliverEnergy;
	public NsgaPartTimetable(PartManager manager, DeviceManager dmanager)
	{
		this(manager, dmanager, null);
	}
	public NsgaPartTimetable(PartManager manager, DeviceManager dmanager, WorkerManager wmanager)
	{
 		super(manager, dmanager, wmanager);
		this.deliverEnergyTable = new long[this.timetable.length];
	}
	@Override
	public NsgaPartTimetable newInstance()
	{
		return new NsgaPartTimetable(manager, dTimetable.getManager(), dTimetable.getWorkerTimetable().manager);
	}
	
	@Override
	public NsgaPartTimetable reset()
	{
		super.reset();
		this.totalDeliverEnergy = 0;
		if(this.deliverEnergyTable != null) Arrays.fill(this.deliverEnergyTable, 0);
		return this;
	}
	@Override
	public FMSOperation executeOrder(final int i_part, final int i_operation)
	{
		return this.executeOrder(i_part,i_operation,-1);
	}
	@Override
	public FMSOperation executeOrder(final int i_part, final int i_operation,final int i_avalWorker)
	{
		FMSOperation operation = nextOperation(i_part, i_operation);
		long deliverTime = calcDeliverTime(i_part, operation.i_device);
		super.executeOrder(i_part, i_operation,i_avalWorker);	//执行后 step 会+1
		
		totalDeliverEnergy += deliverPower * deliverTime;
		deliverEnergyTable[i_part] += deliverPower * deliverTime;
		return operation;
	}
	
	public long getTotalDeliverEnergy()
	{
		return totalDeliverEnergy;
	}
	public long getPartDeliverEnergy(final int i_part)
	{
		return deliverEnergyTable[i_part];
	}
	
	public double getDeviceEnergy(final int i_device)
	{
		FMSResource device = this.dTimetable.getManager().getDevice(i_device);
		long worktime = this.dTimetable.getDeviceWorktime(i_device);
		long starttime = this.dTimetable.getDeviceStarttime(i_device);
		long endtime = this.dTimetable.getDeviceEndtime(i_device);
		
		double energy = device.workpower*worktime + device.freepower*(endtime-starttime-worktime);
		return energy;
	}


	public double getDeviceEnergy()
	{
		int deviceCount = this.dTimetable.getManager().getDevice().length;
		double total = 0;
		for(int i=0; i<deviceCount; i++) total += getDeviceEnergy(i);
		return total;
	}
	public double getDeviceLoad()
	{
		int deviceCount = this.dTimetable.getManager().getDevice().length;
		double total = 0;

		for(int i=0; i<deviceCount; i++) {
			FMSResource device = this.dTimetable.getManager().getDevice(i);
			long worktime = this.dTimetable.getDeviceWorktime(i);
			total += device.workpower*worktime;
		}

		return total;
	}
	
	public long getPartDelayTime(final int i_part)  //jit修改
	{
		long expectTime = this.manager.getPartMission(i_part).expect;
		long delayTime = this.getPartEndtime(i_part) - expectTime;
		return delayTime>0 ? delayTime : 0;
	}

	public long getTotalDelayTime()
	{
		int partCount = this.manager.getPartCount();
		long totalDelay = 0;
		for(int i=0; i<partCount; i++) totalDelay += getPartDelayTime(i);
		return totalDelay;
	}


}
