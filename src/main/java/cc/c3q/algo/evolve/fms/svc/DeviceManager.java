package cc.c3q.algo.evolve.fms.svc;

import java.util.ArrayList;
import java.util.List;

import cc.c3q.algo.evolve.fms.bean.FMSResource;

public class DeviceManager
{
	public final boolean useInsert;
	protected List<FMSResource> deviceArray;	//把每个设备号映射到每个设备
	protected boolean isLocked = false;
	protected long[][] deliverTime = null, dt = null, ws = null;
	
	public DeviceManager(boolean useInsert)
	{
		this.useInsert = useInsert;
		this.deviceArray = new ArrayList<FMSResource>();
	}
	public DeviceManager lock()
	{
		this.isLocked = true;
		return this;
	}
	public long[][] setDeliverTime(long[][] dt, long[][] ws) throws IllegalArgumentException
	{
		if(this.isLocked) throw new IllegalStateException("DeviceManager data is locked!");
		
		int count = deviceArray.size();
		if(dt.length != count) throw new IllegalArgumentException("deliverTime Error");
		
		this.dt = dt; this.ws = ws;
		deliverTime = new long[count][count];
		for(int i=0; i<count; i++)
		{
			FMSResource d1 = deviceArray.get(i);
			if(dt[i].length != count) throw new IllegalArgumentException("deliverTime Error");
			for(int j=0; j<count; j++)
			{
				FMSResource d2 = deviceArray.get(j);
				deliverTime[i][j] = dt[i][j]<0 ? ws[d1.workshop][d2.workshop] : dt[i][j];
			}
		}
		return deliverTime;
	}
	
	public int getSize()
	{
		return deviceArray.size();
	}
	public FMSResource[] getDevice()
	{
		FMSResource[] ret = new FMSResource[deviceArray.size()];
		return deviceArray.toArray(ret);
	}
	public FMSResource getDevice(int index)
	{
		return deviceArray.get(index);
	}
	public int addDevice(FMSResource device)
	{
		if(this.isLocked) throw new IllegalStateException("DeviceManager data is locked!");
		deviceArray.add(device);
		return deviceArray.size()-1;
	}
	
	public long getDeliverTime(int i_to, int i_from)
	{
		if(deliverTime == null) return 0;
		
		return deliverTime[i_from][i_to];
	}
	public long[][] getDT()
	{
		return dt;
	}
	public long[][] getWS()
	{
		return ws;
	}
	
	public String printDeliverTime()
	{
		StringBuilder sb = new StringBuilder();
		for(int i=0; i<deliverTime.length; i++)
		{
			long[] row = deliverTime[i];
			for(int j=0; j<row.length; j++)
			{
				sb.append(String.format("%2d, ", row[j]));
			}
			sb.setLength(sb.length()-2);
			sb.append('\n');
		}
		sb.setLength(sb.length()-1);
		return sb.toString();
	}
	
	@Override
	public String toString() {
		return "DeviceManager [deviceArray=" + deviceArray + ", isLocked=" + isLocked + "]";
	}
}
