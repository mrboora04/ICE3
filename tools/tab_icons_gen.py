# Turns the Design 1.2 tab icons (tab_icons.json) into app/.../ui/components/TabIconData.kt.
# Usage: python3 tools/tab_icons_gen.py app/src/main/java/com/mrboora/plate/ui/components/TabIconData.kt
import json,re,sys
d=json.load(open('/mnt/project-files/design/tab-icons/tab_icons.json'))
COL={'none':'N','currentColor':'I','#D2477A':'C','#FFF9F6':'B','#FFFFFF':'W'}
def attrs(a):
    out={}
    for n,v in re.findall(r'([\w-]+)="([^"]*)"',a): out[n]=v  # last wins (design intent)
    return out
def num(x): return repr(float(x))+'f'
def parse(svg):
    els=[]; group=''; tf=None
    for m in re.finditer(r'<(/?)(\w+)([^>]*?)(/?)>([^<]*)',svg):
        close,tag,a,selfc,text=m.groups()
        if tag=='svg': continue
        if tag=='g':
            if not close:
                ga=attrs(a)
                m2=re.match(r'translate\(12 12\) scale\(([\d.]+)\) translate\(([-\d.]+) ([-\d.]+)\)',ga.get('transform',''))
                if m2: tf=(float(m2.group(1)),-float(m2.group(2)),-float(m2.group(3)))
            group='' if close else attrs(a).get('class',group)
            continue
        if close: continue
        at=attrs(a)
        for kv in at.pop('style','').split(';'):
            if ':' in kv:
                k,v=kv.split(':',1); v=v.strip()
                mv=re.match(r'var\(--(\w+),',v)
                at[k.strip()]={'hole':'#D2477A','badge':'#FFFFFF'}[mv.group(1)] if mv else v
        cls=at.get('class',group)
        if 'fill' in at: fill=COL[at['fill']]
        elif tag=='path' and 'stroke' in at: fill='N'
        else: fill='I'
        stroke=COL.get(at.get('stroke','none'),'N')
        sw=at.get('stroke-width','1')
        if cls=='steam' and tag=='path': fill,stroke,sw='N','I','1.5'
        if cls=='arc': fill,stroke,sw='N','I','3'
        op=at.get('opacity','1')
        if tag=='path': geo=f'P("{at["d"]}")'
        elif tag=='circle':
            geo=f'C({num(at["cx"])}, {num(at["cy"])}, {num(at["r"])}, arc = {"true" if "arc" in cls else "false"})'
        elif tag=='rect': geo=f'R({num(at["x"])}, {num(at["y"])}, {num(at["width"])}, {num(at["height"])}, {num(at.get("rx","0"))})'
        elif tag=='text': geo=f'T({num(at["x"])}, {num(at["y"])}, {num(at["font-size"])})'
        else: raise Exception(tag)
        els.append(f'E({geo}, F.{fill}, F.{stroke}, {num(sw)}, "{cls}", {num(op)})')
    return els, tf
out=['package com.mrboora.plate.ui.components','','// Generated from /mnt/project-files/design/tab-icons/tab_icons.json (Design 1.2, Dec 16) by gen.py.','// Do not edit by hand: change the boards and regenerate.','',
 'import com.mrboora.plate.ui.components.TabArt.C','import com.mrboora.plate.ui.components.TabArt.E','import com.mrboora.plate.ui.components.TabArt.F','import com.mrboora.plate.ui.components.TabArt.Icon','import com.mrboora.plate.ui.components.TabArt.P','import com.mrboora.plate.ui.components.TabArt.R','import com.mrboora.plate.ui.components.TabArt.T','',
 'internal object TabIconData {','    val ALL: List<List<Icon>> = listOf(']
for tab in ['Today','Add food','Progress','Profile']:
    out.append(f'        // {tab}')
    out.append('        listOf(')
    for ic in d[tab]:
        out.append(f'            Icon("{ic["name"]}",')
        for k in ('outline','filled'):
            els,tf=parse(ic[k+'_svg'])
            out.append(f'                {k} = listOf(' + ', '.join(els) + '),')
            s_,cx,cy=tf or (1.0,12.0,12.0)
            out.append(f'                {k}Fit = TabArt.Fit({s_}f, {cx}f, {cy}f),')
        out.append('            ),')
    out.append('        ),')
out+=['    )','}','']
open(sys.argv[1],'w').write('\n'.join(out))
