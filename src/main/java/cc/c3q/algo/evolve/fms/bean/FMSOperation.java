package cc.c3q.algo.evolve.fms.bean;

public class FMSOperation
{
	public int i_device;
	public long time;		//占用设备的时间，单位为毫秒
	
	public FMSOperation() {;}
	public FMSOperation(int i_device, long time) {
		super();
		this.i_device = i_device;
		this.time = time;
	}

	@Override
	public String toString() {
		return "FMSOperation [i_device=" + i_device + ", time=" + time + "]";
	}
}
