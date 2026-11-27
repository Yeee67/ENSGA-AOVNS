package cc.c3q.algo.evolve.fms.svc;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import cc.c3q.algo.evolve.fms.bean.FMSMission;
import cc.c3q.algo.evolve.fms.bean.FMSOrder;

public class PartManager
{
	public final List<FMSMission> missions;
	public final int processCount, importantProcessCount, urgentProcessCount;	//记录工序总数
	public final int importantPartCount, urgentPartCount;						//关重、加急零件个数，废弃
	
	protected final int[] partIndex;			//记录每个零件号对应到每个订单的第几个物品
	protected final FMSOrder.Exist[] partExist;	//记录每个零件号对应的订单物品
	protected final FMSOrder[] partArray;		//把每个零件号映射到每个订单
	protected final FMSMission[] partMission;	//把每个零件号映射到每个任务
	
	public PartManager(final List<FMSMission> missions)
	{
		int processCount = 0, importantProcessCount = 0, urgentProcessCount = 0;
		int importantPartCount = 0, urgentPartCount = 0;
		List<Integer> partIndex = new ArrayList<Integer>();
		List<FMSOrder.Exist> partExist = new ArrayList<FMSOrder.Exist>();
		List<FMSOrder> partArray = new ArrayList<FMSOrder>();
		List<FMSMission> partMission = new ArrayList<FMSMission>();
		for(FMSMission mission : missions)
		{
			for(FMSOrder order : mission.orders)
			{
				for(int i=0; i<order.count; i++)
				{
					partArray.add(order);
					partExist.add(null);
					partIndex.add(i);
					partMission.add(mission);
				}
				processCount += order.count*order.processes.size();
				if(mission.level == 2) {
					importantPartCount += order.count;
					importantProcessCount += order.count*order.processes.size();
				}
				if(mission.level == 3) {
					urgentPartCount += order.count;
					urgentProcessCount += order.count*order.processes.size();
				}
				if(order.exists != null) {
					for(int i=0; i<order.exists.size(); i++)
					{
						FMSOrder.Exist exist = order.exists.get(i);
						partArray.add(order);
						partExist.add(exist);
						partIndex.add(-i);
						partMission.add(mission);
						
						int pc = order.processes.size() - exist.step;
						processCount += pc;
						if(mission.level == 2) importantProcessCount += pc;
						if(mission.level == 3) urgentProcessCount += pc;
					}
					if(mission.level == 2) importantPartCount += order.exists.size();
					if(mission.level == 3) urgentPartCount += order.exists.size();
				}
			}
		}
		int[] iarr = new int[partIndex.size()];
		FMSOrder.Exist[] pext = new FMSOrder.Exist[partExist.size()];
		FMSOrder[] parr = new FMSOrder[partArray.size()];
		FMSMission[] marr = new FMSMission[partMission.size()];
		
		for(int i=0; i<iarr.length; i++) iarr[i] = partIndex.get(i);
		partExist.toArray(pext);
		partArray.toArray(parr);
		partMission.toArray(marr);
		
		this.missions = missions;
		this.partIndex = iarr;
		this.partExist = pext;
		this.partArray = parr;
		this.partMission = marr;
		this.processCount = processCount;
		this.importantProcessCount = importantProcessCount;
		this.urgentProcessCount = urgentProcessCount;
		this.importantPartCount = importantPartCount;
		this.urgentPartCount = urgentPartCount;
	}
	
	public int getPartCount()
	{
		return partIndex.length;
	}
	public int getPartIndex(final int index)
	{
		return partIndex[index];
	}
	public FMSOrder.Exist getPartExist(final int index)
	{
		return partExist[index];
	}
	public int getPartProcessCount (int partId){return getPartInfo(partId).processes.size();}
	public FMSOrder getPartInfo(final int index)
	{
		return partArray[index];
	}
	public int getI_Part(FMSOrder part){
		for(int i=0;i<partArray.length;i++){
			if(partArray[i] == part) return i;
		}
		int a=0;
		if(a==0) new IllegalStateException("partArray No this Part");
		return 0;
	}
	public FMSMission getPartMission(final int index)
	{
		return partMission[index];
	}
	public FMSOrder[] getParts()
	{
		return Arrays.copyOf(partArray, partArray.length);
	}
	
	public int getPartStartProcess(final int index)
	{
		FMSOrder.Exist exist = getPartExist(index);
		return exist==null ? 0 : exist.step;
	}
	public String getPartName(final int index)
	{
		FMSOrder.Exist exist = getPartExist(index);
		if(exist != null) return exist.name;
		
		int i = getPartIndex(index);
		String name = getPartInfo(index).product;
		return name + ":" + i;
	}

}
