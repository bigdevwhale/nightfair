package app.nightfair.game.mirrors

/**
 * The halls chosen for each level: the seed that builds the hall and the steps for three stars, both in base 36.
 * Seeds are chosen on a computer with a solver, so that no hall falls to a push or two by accident.
 * Written by the MakeHalls test; do not edit. Any change to the generator in Mirrors.kt needs a new table.
 */
internal object Halls {
    const val COUNT = 1000
    private val rows by lazy { TABLE.trim().split(Regex("\\s+")) }
    fun salt(n: Int) = rows[n - 1].substringBefore('.').toInt(36)
    fun par(n: Int) = rows[n - 1].substringAfter('.').toInt(36)

    private const val TABLE = """
        0.a 1.5 0.j 4.f 4.f b.8 x.u d.f d.w n.k a.e 22.f 1t.i 3q.u t.o 19.14 1d.k e.o 1t.k h.c
        7.c 1e.m 27.t 15.p d.r 15.d 6c.p x.r h.k 11.i 1.m s.h 1g.y l.k 12.m 7b.12 t.d i.j w.i k.u
        7.s p.s 5m.n f.p 15.n at.n l.o 2d.e a.o 5.r r.r a.r c.u 18.1g 13.a j.f 7.1e 1u.d 1d.k f.p
        f.11 1u.r 14.r f.e y.e n.m 12.y 13.s 22.t 6z.22 b.t k.w d.n 9.p 36.o 3h.t 6.t 8u.f 14.r e.11
        54.o 55.o p.t g.k 3e.t 47.j 18.o a4.13 2w.n 1d.p 1q.n h.s c.t 1o.x 0.x 2f.o g.m i.1b 2i.s y.w
        1l.y 32.j q.p 6.n 1h.n 4s.18 3.t j.m 1a.o q.o 8.x 2.y 2k.y 3.t z.1n 13.x h.r j.z z.13 z.y
        2v.k j.r 24.y 3c.20 d.n 20.r 4.11 15.p z.14 au.1v i.y 23.16 y.x 38.1e 5.r 1z.j 2i.w 3.p 13.1e 63.n
        q.m 3.14 31.r 76.19 1k.13 13.r 2m.z 0.1e e.16 5.w j.2m 38.o cz.r 4s.17 41.11 hk.t 2x.r s.s b.t ax.11
        8.r 1.14 0.14 cj.13 o.k 22.s bv.12 4o.t 8e.r bz.1b 15.o 2v.x 3t.13 65.p 5.x 6g.x bc.u o.k 8a.17 9u.1c
        d.18 60.1l 38.f 5n.1d 6.1v 3p.s 1d.y 3t.1s 21.1n 1q.17 1g.m 4m.1b 2e.1l 28.u 0.p b4.17 7k.1t 54.25 by.14 4.1n
        37.1b 4z.1g 46.16 b8.11 11.t 2h.u 9.18 2q.s y.18 cj.1i 5u.p 6z.u mo.1e xp.x 1h.1d bg.16 1e.z 4.1m xh.y 8k.t
        26.h cc.s 4u.p 9x.1n 3.t 5r.1g 25.1h 56.m 2o.1h 110.1b 58.y 1v.y ad.x 84.2k 1h.19 1k.1g nm.1c 1v.1b 4a.z 0.1o
        3t.12 8y.r 6c.1o 8f.16 2r.r 1i2.1m 6g.1i 2t.x 86.r h.1y 11.19 6w.r 5m.17 2e.1o 4.13 4m.11 4i.z 7.t 8h.t x7.13
        2t.1s fe.17 56.y s.22 2x.x 11.x 2z.o 39.y n1.2k p4.2a 3l.16 23.12 bg.1e 3k.18 3.u 14.18 b.17 c.k ig.14 k0.18
        m4.19 i9.1t i7.19 s.13 6u.u 1a.u o0.18 3b.1b j.2q 1xb.16 27.1s 8f.18 1d.1h dg.u 9.m 8n.20 ii.1q 55.y 41.11 0.1r
        2r.26 76.x iz.2a 1r.11 5d.27 p.18 p3.17 1a.13 md.19 d7.y 7v.13 as.16 bh.16 2p.19 9s.11 d.1s a9.13 2c.12 77.12 1lx.1o
        34.1b 3p.12 17.1r bv.x vz.u 2r.1d 3g.z 1y.1e 1ka.y 7n.1d n.y 8s.22 1b2.11 ag.1g c.18 e9.14 p.1i 1h.m ud.1g yn.1c
        7q.1g xl.1j yo.14 2a.w cf.w 73.1m e6.12 wi.17 1f.1b 6p.16 9s.u 9m.17 42.1t a.16 3c.1n hj.y 2b.r c1.m 57.1o hy.1r
        s.14 78.19 1dh.u n7.1i 140.1v dy.18 14l.1b h9.x ee.u xb.18 3s.12 4q.w bx.1q 9u.1c 55.1m 13.14 2g.1j 3b.12 8b.11 3f.1i
        2t.19 c4.z iz.18 4c.17 8c.22 6a.11 ar.1b 8f.19 2w.1j 76.x 30.11 106.w 1bm.1d ox.y 9r.1c ei.17 3c.13 3i.13 p1.2f e7.16
        1x.1c am.12 gm.1e is.19 4m.14 rd.12 a9.20 2m.1e m7.1d aa.14 65.1d 4b.16 3m.1o o1.w 1l.20 9.1e 5b.1h 2y.z 9n.1o 5y.12
        1f.u 46.1s h.13 v4.21 3w.t bb.12 48.1j 38.13 oh.1q 10m.z h5.r 1mu.1d 5r.14 ft.x aw.k t.y 68.19 1n.y 5u.11 p7.1q
        v.1m 1e.1i 1q.1i gj.x en.1l c1.1i 1gg.27 1b.12 12c.13 um.1s g0.18 2h.19 hh.w 4a.12 9z.17 5w.1o 2a.2a 12w.26 2e2.1r hg.1d
        6n.x 1v.1j av.1l mf.1l 80.20 5a.16 ey.12 81.19 f8.w 1r0.1r 3j.z dc.1t dr.w 7m.1r io.12 pq.14 rs.1h 46.1r 89.18 4n.1d
        14q.1j 5v.1w e.12 15k.1r x.1b cx.1b 7w.1g 31.1d 5t.1c 11.1m 4m.18 19.1g bg.y fl.18 ri.1h 6t.w 8u.1e 8v.1c 15x.1b 1s.18
        5z.1e 9h.1c 3d.1l 1c.14 4r.1b 2g.1c 45.12 4h.11 11a.t 3x.19 op.s hp.1t h.1t mp.19 eb.1l kf.1d rk.21 4t.1h cc.25 o3.1n
        r1.w 5.17 u8.1t ff.1b 11.14 6q.r ep.18 cm.x dv.1e qf.1t o0.1h 2a.1g bk.25 1ce.1q 7e.1d 7n.1b 13o.1e 4m.1b i2.1e f7.w
        4q.19 53.1g 4e.1b 1ok.14 c7.z 1w.u 2rp.17 q.1i 9r.y hc.1m 32.p 1o.1n 38y.1q 4u.22 eb.1q ii.1g 3.12 4b.p 15v.16 ac.21
        b3.y h6.19 nd.1l dd.r hu.1c iw.17 1j7.22 5e.13 5y.19 qo.1j dq.25 5.13 11k.19 1q2.22 7e.13 kb.11 no.z p.13 8k.19 ff.1b
        1.t cu.19 d1.1h 14l.1b 1c.1o dg.13 c7.z k.y 2d.1b rl.14 l1.13 hd.u 64.22 ex.1b 4n.y a.w 1ia.z aa.1m c.1l 1g5.1v
        5.1d g.1l g7.z we.14 s2.1h 1pp.2g 3n.1s 4e.13 ak.12 2o.1n d.1m 14.1r bi.z 5w.u 8a.1n 13s.18 9t.1c 1q.r dl.11 1ga.23
        7.x kv.12 ag.p 46.1g 1p.1c 26.1q e2.17 6e.12 2m.1d og.1e dz.17 bo.1d lc.1v 19d.1x 1h.1o dx.o 5a.16 5d.t u.2p 2v.1s
        1co.1l ws.1t bs.14 b7.p vx.1c 1nr.1c nl.16 4b.2g hc.14 a3.1v 3a.1b 1b1.17 6g.1m 1md.16 1j.17 5.1j fv.z 6.30 37.1j bq.16
        3a.1d pt.1e t5.21 2.18 2.y 5b.1l rj.1o cl.1w u8.r 53.1j rf.12 1e.19 zm.19 ri.1h 5q.1e av.28 1y3.w 49.12 kk.w 2m.1j
        3d.13 12g.14 go.19 wh.12 6v.3v ex.19 hm.1d 2k.13 g0.1w o2.2i 47.z 7m.1o 1a3.11 kl.1o 9u.14 320.2h gm.13 5p.1g r5.1i cc.y
        6g.1c 6r.o gz.14 9n.2n 9q.14 1li.1q b2.z cp.1m 6o.17 18.1t 10.1n 2.18 y.x f.11 1w.u ol.22 9m.z 29.12 l.1g f1.1l
        21.1n 8p.n 52.18 o5.1h fd.1e 1d2.19 jn.1q jw.1o m.t iv.1g 8o.1c t7.2d 68.1e lr.14 sm.s 1pk.25 fy.1i go.1r bl.1m lo.18
        1x.12 7j.1n 7a.1h 48.17 5j.1c w9.z 7x.27 9d.1e al.1d 1f.1r 4m.18 qp.s 5m.22 4a.1x 14.1j qi.1h 8r.23 2u.1m 1d6.t 13u.1i
        7r.1w og.1b 8.1t 79.p 85.12 ia.13 an.u f5.13 3i.1v 5w.r 1n.u 5v.1o 1l1.t 5t.11 5x.1m zc.13 9y.1g 2h.1e 9z.22 zf.19
        3p.w f3.1g yt.t 3q.17 3u.1e fa.1l 1lp.z 2y.13 qo.1t 16i.2g p4.11 eo.1j 2r.s 16y.1h 13.1r 16k.13 2g.12 5b.30 qb.x 2v.18
        4e.12 wk.1j vk.1l dk.y 5v.27 2vh.1n hm.2i ba.1c 2f.1l ez.12 4a.z 5m.w bb.17 9.2p aq.14 22.1q 1j9.1c 1tf.16 fc.o 99.1m
        73.13 7y.17 h0.1g wl.1c 8w.1s e2.1s 69.26 ii.31 zx.1y 9x.1b 78.y 4l.13 z8.1e 7j.1e 1v.1b 7r.1b 101.16 2d.1o 4e.w y9.x
        1q.1j 2.1h gi.16 fo.26 6h.x e2.1l e3.1w 2k.1g 4y.1i bx.12 12a.1e 3v.t w4.1i 1bn.1g 58.1l cr.1b 66.w r.12 3i.2g 5q.1q
        1k.13 i7.12 1qu.20 1n.1r 1a.11 ih.1l 1p7.22 19.1b uy.1m fw.1g 5h.x 2w.11 6r.1g bj.19 1m.t fv.16 k0.1x lg.y 1ta.1q 5m.13
        ae.12 ag.w 7s.1m 1il.z 6h.1j ny.r eg.13 b.18 6d.2r o.1r 1.1c 5s.1q 1vl.1i 1i.16 o1.13 6k.1d tx.1j i2.1g v9.1e x8.1c
        5.13 81.17 12g.4k 12v.1r f5.1w 1bo.1e r4.1b 8e.1t i8.1w ga.2c 1cy.11 21.s 28c.1q 17d.1w ba.1b sn.1g qi.1e 1b.1g c6.z 3z.r
        7q.18 lw.x 7j.2s ce.z cy.1d on.11 s.x 31.1r b.y 1as.1y 5e.17 6r.1b 2c3.17 sb.1l 3l.r v.1w to.19 dk.11 12g.1s df.18
        z.16 4j.1i ra.19 179.13 d7.13 1a9.z 8h.11 hb.1d 8b.s q9.26 6y.u 34.y ra.1b 19d.1b js.17 rr.19 1d5.16 18e.r 72.1r 59.x
        cy.x ai.12 7o.1d jp.21 ab.1c 7j.1g 52.1i ek.11 6o.14 12.1m bm.1b o4.1v 1ed.1d vn.20 jb.12 2b5.1i ji.w 7f.11 3i.13 39.1g
        nj.1i 2f.1g 12k.1c 4p.1e l.11 113.1s 1ym.1e aj.1i st.1h 7s.y 4g.16 90.1m 9x.x 6d.18 g3.1i b4.z rf.1g 7s.w af.1d 12l.z
    """
}
