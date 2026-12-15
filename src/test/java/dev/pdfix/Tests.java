package dev.pdfix;

import java.util.UUID;

public class Tests {
    public static void main(String[] args) {
        if (!Tests.class.desiredAssertionStatus()) throw new AssertionError("Assertions disabled");
        var q = new Index();
        var a = new UUID(0,1);
        var b = new UUID(0,2);
        assert Index.deadline(0,20,600,false)==620;
        assert Index.deadline(620,30,600,false)==620;
        assert Index.deadline(620,30,600,true)==630;
        assert Index.deadline(620,620,600,false)==1220;
        assert q.put(a,620,1);
        assert !q.put(b,620,1);
        for (int i=1;i<=100000;i++) assert q.put(a,620+i,1);
        assert q.queued()==1 && q.size()==1 && q.poll(100619)==null;
        assert q.poll(100620).id().equals(a);
        assert q.poll(Long.MAX_VALUE)==null;
        assert q.put(a,10,2) && q.put(b,5,2);
        assert q.poll(10).id().equals(b);
        q.remove(a);
        q.remove(a);
        assert q.size()==0 && q.queued()==0;
        for (int rate : new int[]{100,1000,5000,10000,50000}) {
            int peak=0, rejected=0, expired=0;
            for (int tick=0;tick<1800;tick++) {
                while (q.poll(tick)!=null) expired++;
                if (tick<1200) for (int i=rate*tick/1200;i<rate*(tick+1)/1200;i++)
                    if (!q.put(new UUID(rate,i),tick+600,20000)) rejected++;
                peak=Math.max(peak,q.size());
                assert q.queued()==q.size() && peak<=20000;
            }
            assert expired+rejected==rate && q.size()==0;
            System.out.println(rate+" peak="+peak+" rejected="+rejected+" expired="+expired);
        }
        for (int i=0;i<20000;i++) assert q.put(new UUID(0,i),100,20000);
        assert q.poll(99)==null;
        for (int i=0;i<20000;i++) assert q.poll(100)!=null;
        assert q.queued()==0 && q.size()==0;
    }
}
