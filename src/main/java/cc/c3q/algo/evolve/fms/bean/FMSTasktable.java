package cc.c3q.algo.evolve.fms.bean;

public class FMSTasktable
{
	public String deviceName, deviceType;
	public String partName, productName;
	public String workername;
	public int index, step, totalstep;
	public long startTime, endTime;

	public double wf;

	protected FMSWorker worker;
	protected FMSOrder order;
	protected FMSResource device;
	public FMSTasktable() {;}
	public FMSTasktable(FMSWorker worker,FMSResource device, FMSOrder order, String partName, int index, int step, int totalstep, long startTime, long endTime,double wf)
	{
		super();
		this.order = order;
		this.device = device;
		this.worker=worker;

		this.deviceType = device.type;
		this.deviceName = device.name;
		this.workername = worker.name;
		this.partName = partName==null ? "#"+device.name+"#" : partName;
		this.productName = order==null ? "#"+device.name+"#" : order.product;
		this.index = index;
		this.step = step;
		this.totalstep = totalstep;
		this.startTime = startTime;
		this.endTime = endTime;
		this.wf = wf;
	}
	public FMSTasktable(String deviceType, String deviceName, FMSOrder order, String partName, int index, int step, int totalstep, long startTime, long endTime,double wf)
	{
		super();
		this.order = order;
		this.device = null;
		
		this.deviceType = deviceType;
		this.deviceName = deviceName;
		this.partName = partName==null ? "#"+device.name+"#" : partName;
		this.productName = order==null ? "#"+device.name+"#" : order.product;
		this.index = index;
		this.step = step;
		this.totalstep = totalstep;
		this.startTime = startTime;
		this.endTime = endTime;
		this.wf = wf;
	}
	
	public FMSOrder order()
	{
		return order;
	}
	public FMSResource device()
	{
		return device;
	}
	public FMSWorker worker(){return worker;}
	
	@Override
	public String toString() {
		return "FMSTasktable [workername="+workername+"deviceName=" + deviceName + ", deviceType=" + deviceType + ", partName=" + partName
				+ ", productName=" + productName + ", index=" + index + ", step=" + step + ", totalstep=" + totalstep
				+ ", startTime=" + startTime + ", endTime=" + endTime + "wf = "+wf+"]";

	}
}
