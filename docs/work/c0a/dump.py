import sqlite3,sys
c=sqlite3.connect(sys.argv[1]); print('user_version',c.execute('pragma user_version').fetchone()[0])
for (t,) in c.execute("select name from sqlite_master where type='table' and name not like 'sqlite_%' and name not like 'android_%' order by 1").fetchall():
    print(t,c.execute(f'select count(*) from "{t}"').fetchone()[0], [r[1] for r in c.execute(f'pragma table_info("{t}")')] if t in('widget','widget_old') else '')
