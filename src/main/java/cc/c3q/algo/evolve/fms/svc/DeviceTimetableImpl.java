package cc.c3q.algo.evolve.fms.svc;

public interface DeviceTimetableImpl
{
	public DeviceTimetableImpl reset();
	public DeviceManager getManager();
	public WorkerTimetable getWorkerTimetable();
	public long getEndtime();
	public long getDeviceWorktime(final int i_device);
	public long getDeviceStarttime(final int i_device);
	public long getDeviceEndtime(final int i_device);
	public long calcTime(final int i_device, final long starttime, final long duration);	//返回完工时间
	public long calcTime(final int i_avalWorker, final int i_device, final long starttime, final long duration);	//返回完工时间
	public long use(final int i_device, final long starttime, final long duration);			//返回完工时间
	public long use(final int i_avalWorker, final int i_device, final long starttime, final long duration);			//返回完工时间
	public int getRealWorker(final int i_avalWorker, final int i_device); //返回真实工人号
}
