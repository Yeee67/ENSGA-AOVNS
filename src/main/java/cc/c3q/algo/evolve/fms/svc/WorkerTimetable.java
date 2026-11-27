package cc.c3q.algo.evolve.fms.svc;

import java.util.Arrays;

import cc.c3q.algo.evolve.fms.bean.FMSWorker;

public class WorkerTimetable
{
    public final WorkerManager manager;
    protected final long[] timetable, starttime, worktime;
    protected final double[] fatigue;
    protected long endtime = 0;
    protected  double MaxFatigue;
//    final double μ=0.038;  //定义疲劳恢复率
    final double MAXFG=0.85;
    protected final long[] workReadyTime;
    protected double endFatigue = 0;

    public WorkerTimetable(final WorkerManager manager)
    {

        this.manager = manager;
        this.timetable = new long[manager==null ? 0 : manager.getSize()];  //存放所有机器加工结束的时间
        this.starttime = new long[timetable.length];
        this.worktime = new long[timetable.length];
        this.fatigue = new double[timetable.length];
        this.workReadyTime = new long[timetable.length];
        this.reset();
    }
    public WorkerTimetable reset()
    {
        this.MaxFatigue=0;
        long endFatigue = 0;
        Arrays.fill(timetable, 0);
        Arrays.fill(starttime, -1);
        Arrays.fill(worktime, 0);
        Arrays.fill(workReadyTime, 0);
        Arrays.fill(fatigue, 0);
        this.endtime = 0;
        this.endFatigue = endFatigue;
        return this;
    }

    public WorkerManager getManager()
    {
        return this.manager;
    }
    public long getEndtime()
    {
        return endtime;
    }
    public double getEndFatigue() { return endFatigue; }
    public double getMaxFatigue(){ return MaxFatigue; }

    public long getWorkerWorktime(final int i_worker)
    {
        return worktime[i_worker];
    }
    public void changeWorkerWorktime(final int i_worker,long value)
    {
         worktime[i_worker]=value;
    }
    public double getWorkerFatigue(final int i_worker)
    {
        return fatigue[i_worker];
    }
    public long getWorkerWorkTime(final int i_worker){return this.worktime[i_worker];}
    public long getWorkerStarttime(final int i_worker)
    {
        long ret = starttime[i_worker];
        return ret==-1 ? 0 : ret;
    }
    public long getWorkerEndtime(final int i_worker)
    {
        return timetable[i_worker];
    }

    //返回完工时间  模拟
    public long calcTime(final int i_worker, final long starttime, final long duration)
    {
        if(i_worker < 0){
            return duration +  starttime;
        } else {

            long ed = 0;
            ed = duration + Math.max(Math.max(timetable[i_worker], starttime), workReadyTime[i_worker]);
            return ed;
        }
    }

    //返回完工时间  实际
    public long use(final int i_worker, final long starttime,   long duration)
    {
//        duration = (long) ((1+fatigue[i_worker]*0.2)*duration);
        long ed = 0;
        if(i_worker < 0){
            ed = duration + starttime;
        } else {
            long idleTime = Math.max(0, starttime - timetable[i_worker]);
            recoverFatigue(i_worker, idleTime);
            double beforeFatigue = fatigue[i_worker];
            fatigue[i_worker] = calFatigue(i_worker, duration);
            endFatigue += fatigue[i_worker]-beforeFatigue;
            if(MAXFG > fatigue[i_worker]){
                workReadyTime[i_worker] = ed;

            }else{



                double recoveryTime = calculateRecoveryTime(i_worker);
                fatigue[i_worker] = MaxFatigue;


                workReadyTime[i_worker] = ed + (long)recoveryTime;

            }
            calMaxFatigue(fatigue);
            ed = duration + Math.max(Math.max(timetable[i_worker], starttime), workReadyTime[i_worker]);
            timetable[i_worker] = ed;
            worktime[i_worker] += duration;
            if(this.starttime[i_worker] == -1) this.starttime[i_worker] = ed-duration;

        }
        if(this.endtime < ed) this.endtime = ed;

        return ed;
    }
    // 计算恢复时间
    private double calculateRecoveryTime(int i_worker) {
        if (fatigue[i_worker] <= 0) { // 计算恢复到疲劳值小于1所需的时间  这里需要防止log(0)的情况
            return 0; // 疲劳值为0或负数，不需要恢复
        } else {

            return -(1 / manager.getWorker(i_worker).μ) * Math.log(MAXFG / fatigue[i_worker]);
        }
    }
    private double calFatigue(final int i_worker , final long processTime){
         double fa = 1-(1-fatigue[i_worker])*Math.exp(-manager.getWorker(i_worker).fgrate * processTime);
        return (double) Math.round(fa * 100) / 100; //精度取3位
    }

    private void recoverFatigue(int i_worker, long time){
        double fa = fatigue[i_worker]*Math.exp(-time*manager.getWorker(i_worker).μ);
        fatigue[i_worker] = (double) Math.round(fa * 100) / 100;
        if(fatigue[i_worker]<=0)  fatigue[i_worker]=0;
    }
    public int getBestFiWorkerIndex(){
        int index =0; double maxFig = 0;
        for(int i=0;i<timetable.length;i++){
            if(maxFig <= fatigue [i]){index = i; maxFig = fatigue [i]; }
        }
        return index ;
    }
    protected void calMaxFatigue(double[] fatigue){
        for( double workerfatigue : fatigue){
            if(workerfatigue > MaxFatigue) MaxFatigue = workerfatigue;
        }
    }
    public void printTime(long[] arr)
    {
        System.arraycopy(timetable, 0, arr, 0, timetable.length);
    }
    public void printTime()
    {
        for(int i=0; i<timetable.length; i++)
        {
            FMSWorker worker = manager.getWorker(i);
            System.out.println(worker + " " + timetable[i]);
        }
    }

//    public static class WorkerUsageDetails {
//        public final long ed;  // 当前任务实际加工完成的时间点
//        public final long actualDuration;     // 当前任务受疲劳影响后的实际加工时长
//        public final long workerNextAvailableTime; // 工人完成此任务并包含必要休息后，下一次可用的时间点
//
//        public WorkerUsageDetails(long ed, long actualDuration) {
//            this.ed = taskProcessingEndTime;
//            this.actualDuration = actualTaskDuration;
//            this.workerNextAvailableTime = workerNextAvailableTime;
//        }
//    }
}
