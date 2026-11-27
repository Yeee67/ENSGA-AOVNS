package cc.c3q.algo.evolve.fms.svc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cc.c3q.algo.evolve.fms.bean.FMSResource;
import cc.c3q.algo.evolve.fms.bean.FMSWorker;

public class WorkerManager
{
    protected List<FMSWorker> workerArray;	//把每个工人号映射到每个工人
    protected Map<FMSWorker, Integer> workerMap;

    public WorkerManager()
    {
        this.workerArray = new ArrayList<FMSWorker>();
        this.workerMap = new HashMap<FMSWorker, Integer>();
    }
    public int getSize()
    {
        return workerArray.size();
    }
    public FMSWorker[] getWorker()
    {
        FMSWorker[] ret = new FMSWorker[workerArray.size()];
        return workerArray.toArray(ret);
    }
    public FMSWorker getWorker(int index)
    {
        return workerArray.get(index);
    }
    public int getWorkerIndex(FMSWorker worker)
    {
        return workerMap.get(worker);
    }
    public int addWorker(FMSWorker worker)
    {
        int index = workerArray.size();
        workerArray.add(worker);
        workerMap.put(worker, index);
        return index;
    }

    @Override
    public String toString() {
        return "WorkerManager [workerArray=" + workerArray+ "]";
    }
}
