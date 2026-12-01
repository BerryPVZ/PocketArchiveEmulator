/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Bounded workers with independent progress and cancellation for every job. */
final class PocketTransferQueue {
    enum State {QUEUED,RUNNING,CHECKING,COMPLETED,FAILED,CANCELLED,INTERRUPTED}
    static final class Job {
        final String id,title,url; volatile State state=State.QUEUED;
        volatile long done,total=-1;volatile boolean cancelled;volatile String error="",path="";volatile Runnable abort;
        Job(String id,String title,String url){this.id=id;this.title=title;this.url=url;}
        boolean active(){return state==State.QUEUED||state==State.RUNNING||state==State.CHECKING;}
        String status(){return cancelled&&active()?"Cancelling…":state==State.INTERRUPTED?"Interrupted — tap Retry":state.toString().substring(0,1)+state.toString().substring(1).toLowerCase(Locale.ROOT);}
    }
    interface Runner {String run(Job job)throws Exception;}
    private final ExecutorService workers=Executors.newFixedThreadPool(6);
    private final List<Job> jobs=new ArrayList<>();private final Runner runner;private final Runnable changed;
    private int limit,running;private boolean closed,cancellingAll;
    PocketTransferQueue(int limit,List<Job> restored,Runner runner,Runnable changed){this.limit=Math.max(1,Math.min(6,limit));this.runner=runner;this.changed=changed;for(Job j:restored){if(j.active())j.state=State.INTERRUPTED;jobs.add(j);}}
    synchronized Job enqueue(String title,String url){
        if(closed)throw new IllegalStateException("Queue closed");
        for(Job j:jobs)if(j.url.equals(url)&&(j.active()||j.state==State.COMPLETED&&new File(j.path).isFile()))return j;
        Job job=new Job(UUID.randomUUID().toString(),title,url);jobs.add(job);changed.run();pump();return job;
    }
    synchronized List<Job> snapshot(){return new ArrayList<>(jobs);}
    synchronized int limit(){return limit;}
    synchronized int activeCount(){int n=0;for(Job j:jobs)if(j.active())n++;return n;}
    synchronized int runningCount(){return running;}
    synchronized void setLimit(int value){limit=Math.max(1,Math.min(6,value));changed.run();pump();}
    synchronized Job find(String id){for(Job j:jobs)if(j.id.equals(id))return j;return null;}
    synchronized void retry(Job j){if(closed||j.active()||j.state==State.COMPLETED)return;j.cancelled=false;j.done=0;j.total=-1;j.error="";j.path="";j.state=State.QUEUED;changed.run();pump();}
    synchronized void cancel(Job j){if(!j.active()||j.cancelled)return;j.cancelled=true;if(j.state==State.QUEUED)j.state=State.CANCELLED;Runnable abort=j.abort;if(abort!=null){Thread t=new Thread(abort,"pocket-cancel");t.setDaemon(true);t.start();}changed.run();pump();}
    synchronized void cancelAll(){cancellingAll=true;try{for(Job j:new ArrayList<>(jobs))cancel(j);}finally{cancellingAll=false;}pump();}
    synchronized void clearFinished(){jobs.removeIf(j->!j.active());changed.run();}
    private void pump(){if(closed||cancellingAll)return;for(Job j:jobs){if(running>=limit)break;if(j.state!=State.QUEUED)continue;j.state=State.RUNNING;running++;changed.run();workers.execute(()->execute(j));}}
    private void execute(Job job){
        String result=null;Exception failure=null;try{if(job.cancelled)throw new IOException("Cancelled");result=runner.run(job);}catch(Exception e){failure=e;}
        synchronized(this){job.abort=null;running--;if(failure==null){job.path=result;job.state=State.COMPLETED;job.cancelled=false;}else{job.error=failure.getMessage()==null?failure.toString():failure.getMessage();job.state=job.cancelled?State.CANCELLED:State.FAILED;}changed.run();pump();}
    }
    synchronized void close(){closed=true;cancelAll();workers.shutdown();}
}
