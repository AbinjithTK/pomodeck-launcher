import sqlite3
c=sqlite3.connect('before.db')
c.execute("insert into widget(id,name,spec,rev,state,source,page,gx,gy,gw,gh,created,updated) values('w_c0a','Test','{}',2,'placed','local',3,0,0,2,2,1,1)")
c.execute("insert into widget_old(widget_id,rev,spec,at) values('w_c0a',1,'{}',1)")
c.execute("insert into widget_row(widget_id,tbl,data,at) values('w_c0a','t','{}',1)")
c.commit(); c.close()
