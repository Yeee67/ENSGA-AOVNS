package cc.c3q.algo.evolve.fms.svc;

import java.util.Arrays;

import cc.c3q.algo.evolve.fms.bean.FMSOperation;
import cc.c3q.algo.evolve.fms.bean.FMSProcess;
import cc.c3q.algo.evolve.fms.bean.FMSResource;
import cc.c3q.algo.evolve.fms.bean.FMSWorker;

public class DeviceTimetable implements DeviceTimetableImpl
{
	protected final DeviceManager manager;

	public final WorkerTimetable wTimetable;
	protected final long[] timetable, starttime, worktime;
	protected long endtime = 0;

	public DeviceTimetable(final DeviceManager manager, final WorkerManager wmanager)
	{
		this.manager = manager.lock();
		this.timetable = new long[manager.getSize()];  //存放所有机器加工结束的时间
		this.starttime = new long[timetable.length];
		this.worktime = new long[timetable.length];
		this.wTimetable = new WorkerTimetable(wmanager);
		this.reset();
	}
	public DeviceTimetable reset()
	{
		long endtime = 0;
		for(int i=0; i<timetable.length; i++)
		{
			long delay = manager.getDevice(i).delay;
			timetable[i] = delay;
			if(endtime < delay) endtime = delay;
		}
		Arrays.fill(starttime, -1);
		Arrays.fill(worktime, 0);
		
		this.endtime = endtime;
		wTimetable.reset();
		return this;
	}
	
	public DeviceManager getManager()
	{
		return this.manager;
	}
	public WorkerTimetable getWorkerTimetable() {return this.wTimetable;}
	public long getEndtime()
	{
		return endtime;
	}
	public long getDeviceWorktime(final int i_device)
	{
		return worktime[i_device];
	}
	public long getDeviceStarttime(final int i_device)
	{
		long ret = starttime[i_device];
		return ret==-1 ? 0 : ret;
	}
	public long getDeviceEndtime(final int i_device)
	{
		return timetable[i_device];
	}

	public int getRealWorker(final int i_avalWorker, final int i_device)
	{
		FMSResource dv = this.manager.getDevice(i_device);
		if(dv.workers.size() <=i_avalWorker)
			System.out.println("The Device's workers no this i_avalWorker Id ");
		FMSWorker worker = dv.workers.get(i_avalWorker);
		return wTimetable.manager.getWorkerIndex(worker);
	}

	//返回完工时间  模拟
	public long calcTime(final int i_device, final long starttime, final long duration)
	{
		return this.calcTime(-1,i_device,starttime,duration);
	}
	public long calcTime(final int i_avalWorker,final int i_device, final long starttime, final long duration)
	{
		int i_worker = i_avalWorker<0 ? i_avalWorker : this.getRealWorker(i_avalWorker, i_device);
		long ctime = Math.max(timetable[i_device], starttime);
		return this.wTimetable.calcTime(i_worker, ctime, duration);
	}
	//返回完工时间  实际
	public long use(final int i_device, final long starttime, final long duration)
	{
		return this.use(-1, i_device, starttime, duration);
	}
	public long use(final int i_avalWorker, final int i_device, final long starttime, final long duration)
	{

		int i_worker = i_avalWorker<0 ? i_avalWorker : this.getRealWorker(i_avalWorker, i_device);
		long ctime = Math.max(timetable[i_device], starttime);
		long ed = this.wTimetable.use(i_worker, ctime, duration);

		timetable[i_device] = ed;
		worktime[i_device] += duration;
		if(this.starttime[i_device] == -1) this.starttime[i_device] = ed-duration;
		if(this.endtime < ed) this.endtime = ed;
		return ed;
	}

	
	public void printTime(long[] arr)
	{
		System.arraycopy(timetable, 0, arr, 0, timetable.length);
	}
	public void printTime()
	{
		for(int i=0; i<timetable.length; i++)
		{
			FMSResource device = manager.getDevice(i);
			System.out.println(device + " " + timetable[i]);
		}
	}
}
