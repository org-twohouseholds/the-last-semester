package com.extracreditstudios.thelastsemester.server.db;

import java.sql.SQLException;
import java.sql.SQLRecoverableException;
import java.sql.SQLTransientException;

public class DBHelper {

    private static final int MAX_ATTEMPTS = 3;


    public interface SqlWork<T> {
        T run() throws SQLException;
    }

    public static<T> T runWithRetry(SqlWork<T> work) throws SQLException {
        long delayMs = 200;
        for(int i = 1;; i++) {
            try{
                return work.run();
            } catch(SQLTransientException | SQLRecoverableException e){
                if(i == MAX_ATTEMPTS) {
                    throw e;
                }
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    System.getLogger(DBHelper.class.getName()).log(System.Logger.Level.ERROR,
                        "Retry-Thread was interrupted.", interrupted);
                    throw e;
                }
                delayMs *=2;
            }
        }
    }
}
