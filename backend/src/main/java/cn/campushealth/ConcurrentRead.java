// 【后端】【工作台】合并同时等待公共数据的读取，后续刷新仍会重新查库。
package cn.campushealth;

import java.util.function.Supplier;

final class ConcurrentRead<T> {
    private volatile long generation;
    private T last;

    T read(Supplier<T> load){
        long observed=generation;
        synchronized(this){
            // 只接受本次请求到达后才启动的查询。若上次查询抛错，等待者重新读取。
            if(observed==generation || last==null){
                generation++;
                last=null;
                last=load.get();
            }
            return last;
        }
    }
}
