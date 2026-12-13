from __future__ import annotations

import json
import shutil
import subprocess
import tempfile
import zipfile
from pathlib import Path

import fitz
from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.style import WD_STYLE_TYPE
from docx.enum.table import WD_ALIGN_VERTICAL, WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_TAB_ALIGNMENT, WD_TAB_LEADER
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Inches, Pt, RGBColor

BASE = Path(__file__).resolve().parent
OUTPUT = BASE.parent / "AI智能知识库问答平台-课程设计报告.docx"
PDF_OUTPUT = OUTPUT.with_suffix(".pdf")
ASSETS = BASE / "assets"
TEMPLATE = Path(r"C:\Users\王瀚\Desktop\7.课程设计报告（模板）.docx")
SOFFICE = Path(r"C:\Program Files\LibreOffice\program\soffice.exe")

FONT_CN = "宋体"
FONT_HEI = "黑体"
FONT_EN = "Times New Roman"
FONT_MONO = "Consolas"
BLACK = RGBColor(0, 0, 0)
INK = RGBColor(0x22, 0x28, 0x2F)
MUTED = RGBColor(0x59, 0x63, 0x6E)
RED = RGBColor(0xB8, 0x24, 0x24)
BLUE = "1F3A5F"
LIGHT_BLUE = "EDF3F8"
LIGHT_GRAY = "F3F5F7"
BORDER = "C9D1D9"

TOC_ENTRIES = [
    (1, "1 引言"),
    (2, "1.1 项目背景与意义"),
    (2, "1.2 项目目标与范围"),
    (2, "1.3 开发环境与团队分工"),
    (1, "2 相关技术"),
    (2, "2.1 Vue 3 与 MVVM"),
    (2, "2.2 Spring Boot 3 与 MyBatis-Plus"),
    (2, "2.3 MySQL 8 与事务机制"),
    (2, "2.4 JWT、BCrypt 与拦截器"),
    (2, "2.5 RAG 与向量检索"),
    (1, "3 需求分析"),
    (2, "3.1 角色与权限需求"),
    (2, "3.2 功能需求"),
    (2, "3.3 文档状态与异常分支"),
    (2, "3.4 非功能需求"),
    (1, "4 系统总体设计"),
    (2, "4.1 系统总体架构"),
    (2, "4.2 模块划分"),
    (2, "4.3 核心业务流程"),
    (2, "4.4 接口设计"),
    (1, "5 数据库设计"),
    (2, "5.1 数据模型与表结构"),
    (2, "5.2 索引与查询优化"),
    (2, "5.3 事务与一致性"),
    (2, "5.4 数据生成与运维"),
    (1, "6 系统实现"),
    (2, "6.1 后端工程结构"),
    (2, "6.2 认证与权限"),
    (2, "6.3 文档上传与审核"),
    (2, "6.4 RAG 问答与拒答"),
    (2, "6.5 反馈、日志与统计"),
    (2, "6.6 前端与后端衔接"),
    (1, "7 测试与结果"),
    (2, "7.1 单元测试与构建"),
    (2, "7.2 接口冒烟测试"),
    (2, "7.3 功能测试设计"),
    (2, "7.4 全链路联调结果"),
    (1, "8 总结与展望"),
    (1, "参考文献"),
]


def extract_logo() -> Path:
    ASSETS.mkdir(parents=True, exist_ok=True)
    logo = ASSETS / "logo.png"
    if logo.exists():
        return logo
    with zipfile.ZipFile(TEMPLATE) as archive:
        image = archive.read("word/media/image1.png")
    logo.write_bytes(image)
    return logo


def set_run_font(run, size=10.5, bold=False, color=INK, name=FONT_CN, italic=False):
    run.font.name = name
    run.font.size = Pt(size)
    run.font.bold = bold
    run.font.italic = italic
    run.font.color.rgb = color
    rpr = run._element.get_or_add_rPr()
    rfonts = rpr.find(qn("w:rFonts"))
    if rfonts is None:
        rfonts = OxmlElement("w:rFonts")
        rpr.append(rfonts)
    rfonts.set(qn("w:ascii"), FONT_EN if name == FONT_EN else name)
    rfonts.set(qn("w:hAnsi"), FONT_EN if name == FONT_EN else name)
    rfonts.set(qn("w:eastAsia"), FONT_CN if name != FONT_HEI else FONT_HEI)


def clear_body(doc):
    body = doc._element.body
    for child in list(body):
        if child.tag != qn("w:sectPr"):
            body.remove(child)


def init_styles(doc):
    normal = doc.styles["Normal"]
    normal.font.name = FONT_CN
    normal.font.size = Pt(10.5)
    normal.font.color.rgb = INK
    normal._element.rPr.rFonts.set(qn("w:eastAsia"), FONT_CN)
    normal.paragraph_format.line_spacing = 1.5
    normal.paragraph_format.space_after = Pt(0)

    for level, size, align, indent in [
        (1, 15, WD_ALIGN_PARAGRAPH.CENTER, 0),
        (2, 12, WD_ALIGN_PARAGRAPH.LEFT, Cm(0.74)),
        (3, 10.5, WD_ALIGN_PARAGRAPH.LEFT, Cm(0.74)),
    ]:
        style = doc.styles[f"Heading {level}"]
        style.font.name = FONT_HEI
        style.font.size = Pt(size)
        style.font.bold = True
        style.font.color.rgb = BLACK
        style._element.rPr.rFonts.set(qn("w:eastAsia"), FONT_HEI)
        style.paragraph_format.alignment = align
        style.paragraph_format.first_line_indent = indent
        style.paragraph_format.page_break_before = False
        style.paragraph_format.space_before = Pt(12 if level == 1 else 8)
        style.paragraph_format.space_after = Pt(8 if level == 1 else 4)
        style.paragraph_format.keep_with_next = True

    caption = doc.styles.add_style("Figure Caption", WD_STYLE_TYPE.PARAGRAPH)
    caption.base_style = doc.styles["Normal"]
    caption.font.name = FONT_HEI
    caption.font.size = Pt(9)
    caption.font.color.rgb = MUTED
    caption._element.rPr.rFonts.set(qn("w:eastAsia"), FONT_HEI)
    caption.paragraph_format.alignment = WD_ALIGN_PARAGRAPH.CENTER
    caption.paragraph_format.space_before = Pt(3)
    caption.paragraph_format.space_after = Pt(8)


def setup_section(section):
    section.page_width = Cm(21)
    section.page_height = Cm(29.7)
    section.top_margin = Cm(2.2)
    section.bottom_margin = Cm(2.0)
    section.left_margin = Cm(2.3)
    section.right_margin = Cm(2.3)
    section.header_distance = Cm(1.1)
    section.footer_distance = Cm(1.0)


def clear_header_footer(section):
    section.header.is_linked_to_previous = False
    section.footer.is_linked_to_previous = False
    for paragraph in section.header.paragraphs:
        paragraph.text = ""
    for paragraph in section.footer.paragraphs:
        paragraph.text = ""


def add_header(section):
    clear_header_footer(section)
    paragraph = section.header.paragraphs[0]
    paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = paragraph.add_run("贵州大学期末综合报告")
    set_run_font(run, size=9, color=MUTED, name=FONT_CN)
    ppr = paragraph._p.get_or_add_pPr()
    pbdr = ppr.find(qn("w:pBdr"))
    if pbdr is None:
        pbdr = OxmlElement("w:pBdr")
        ppr.append(pbdr)
    bottom = OxmlElement("w:bottom")
    bottom.set(qn("w:val"), "single")
    bottom.set(qn("w:sz"), "6")
    bottom.set(qn("w:space"), "4")
    bottom.set(qn("w:color"), "718096")
    pbdr.append(bottom)


def add_field(paragraph, instruction: str, fallback="1", size=8.5):
    run = paragraph.add_run()
    set_run_font(run, size=size, color=MUTED)
    begin = OxmlElement("w:fldChar")
    begin.set(qn("w:fldCharType"), "begin")
    instr = OxmlElement("w:instrText")
    instr.set(qn("xml:space"), "preserve")
    instr.text = instruction
    separate = OxmlElement("w:fldChar")
    separate.set(qn("w:fldCharType"), "separate")
    text = OxmlElement("w:t")
    text.text = fallback
    end = OxmlElement("w:fldChar")
    end.set(qn("w:fldCharType"), "end")
    run._r.extend([begin, instr, separate, text, end])


def add_footer(section, roman=False, restart=False):
    clear_header_footer(section)
    paragraph = section.footer.paragraphs[0]
    paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
    if not roman:
        run = paragraph.add_run("第 ")
        set_run_font(run, size=8.5, color=MUTED)
    add_field(paragraph, r"PAGE \* ROMAN" if roman else "PAGE")
    if not roman:
        run = paragraph.add_run(" 页")
        set_run_font(run, size=8.5, color=MUTED)
    if restart:
        sect_pr = section._sectPr
        pg_num = sect_pr.find(qn("w:pgNumType"))
        if pg_num is None:
            pg_num = OxmlElement("w:pgNumType")
            sect_pr.append(pg_num)
        pg_num.set(qn("w:start"), "1")


def add_p(doc, text: str, indent=True, align=WD_ALIGN_PARAGRAPH.JUSTIFY,
          size=10.5, color=INK, before=0, after=0, line=1.5, bold_prefix=None):
    paragraph = doc.add_paragraph()
    paragraph.alignment = align
    paragraph.paragraph_format.space_before = Pt(before)
    paragraph.paragraph_format.space_after = Pt(after)
    paragraph.paragraph_format.line_spacing = line
    if indent:
        paragraph.paragraph_format.first_line_indent = Cm(0.74)
    if bold_prefix and text.startswith(bold_prefix):
        run = paragraph.add_run(bold_prefix)
        set_run_font(run, size=size, bold=True, color=color)
        text = text[len(bold_prefix):]
    run = paragraph.add_run(text)
    set_run_font(run, size=size, color=color)
    return paragraph


def add_bullet(doc, text: str):
    paragraph = doc.add_paragraph()
    paragraph.paragraph_format.left_indent = Cm(0.85)
    paragraph.paragraph_format.first_line_indent = Cm(-0.45)
    paragraph.paragraph_format.line_spacing = 1.35
    paragraph.paragraph_format.space_after = Pt(1)
    bullet = paragraph.add_run("•  ")
    set_run_font(bullet, size=10.2, color=INK)
    run = paragraph.add_run(text)
    set_run_font(run, size=10.2, color=INK)


def add_h(doc, level: int, text: str, page_break=False):
    if page_break:
        doc.add_page_break()
    paragraph = doc.add_paragraph(style=f"Heading {level}")
    run = paragraph.add_run(text)
    size = 15 if level == 1 else 12 if level == 2 else 10.5
    set_run_font(run, size=size, bold=True, color=BLACK, name=FONT_HEI)
    return paragraph


def set_cell_shading(cell, fill):
    tc_pr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:fill"), fill)
    tc_pr.append(shd)


def set_cell_margins(cell, top=55, bottom=55, left=80, right=80):
    tc = cell._tc
    tc_pr = tc.get_or_add_tcPr()
    tc_mar = tc_pr.first_child_found_in("w:tcMar")
    if tc_mar is None:
        tc_mar = OxmlElement("w:tcMar")
        tc_pr.append(tc_mar)
    for tag, value in (("top", top), ("bottom", bottom), ("start", left), ("end", right)):
        node = OxmlElement(f"w:{tag}")
        node.set(qn("w:w"), str(value))
        node.set(qn("w:type"), "dxa")
        tc_mar.append(node)


def set_table_borders(table, color=BORDER, size=4):
    tbl_pr = table._tbl.tblPr
    borders = OxmlElement("w:tblBorders")
    for edge in ("top", "left", "bottom", "right", "insideH", "insideV"):
        node = OxmlElement(f"w:{edge}")
        node.set(qn("w:val"), "single")
        node.set(qn("w:sz"), str(size))
        node.set(qn("w:space"), "0")
        node.set(qn("w:color"), color)
        borders.append(node)
    tbl_pr.append(borders)


def mark_row_no_split(row):
    tr_pr = row._tr.get_or_add_trPr()
    cant = OxmlElement("w:cantSplit")
    tr_pr.append(cant)


def repeat_header(row):
    tr_pr = row._tr.get_or_add_trPr()
    tbl_header = OxmlElement("w:tblHeader")
    tbl_header.set(qn("w:val"), "true")
    tr_pr.append(tbl_header)


def add_table(doc, headers, rows, widths_cm, font_size=8.6, caption=None):
    if caption:
        p = doc.add_paragraph(style="Figure Caption")
        p.paragraph_format.keep_with_next = True
        p.paragraph_format.space_after = Pt(3)
        run = p.add_run(caption)
        set_run_font(run, size=9, bold=True, color=INK, name=FONT_HEI)
    table = doc.add_table(rows=1, cols=len(headers))
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = False
    set_table_borders(table)
    header = table.rows[0]
    repeat_header(header)
    mark_row_no_split(header)
    for index, (cell, text) in enumerate(zip(header.cells, headers)):
        cell.width = Cm(widths_cm[index])
        set_cell_shading(cell, BLUE)
        set_cell_margins(cell)
        cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER
        p = cell.paragraphs[0]
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        p.paragraph_format.space_after = Pt(0)
        run = p.add_run(str(text))
        set_run_font(run, size=font_size, bold=True, color=RGBColor(255, 255, 255), name=FONT_HEI)
    for row_index, values in enumerate(rows):
        row = table.add_row()
        mark_row_no_split(row)
        for col_index, (cell, value) in enumerate(zip(row.cells, values)):
            cell.width = Cm(widths_cm[col_index])
            set_cell_margins(cell)
            cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER
            if row_index % 2 == 1:
                set_cell_shading(cell, LIGHT_BLUE)
            p = cell.paragraphs[0]
            p.paragraph_format.space_after = Pt(0)
            p.paragraph_format.line_spacing = 1.15
            p.alignment = WD_ALIGN_PARAGRAPH.LEFT if col_index else WD_ALIGN_PARAGRAPH.CENTER
            run = p.add_run(str(value))
            set_run_font(run, size=font_size, color=INK)
    doc.add_paragraph().paragraph_format.space_after = Pt(0)
    return table


def add_figure(doc, filename, caption, width_in=5.9):
    path = ASSETS / filename
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(4)
    p.paragraph_format.space_after = Pt(2)
    p.paragraph_format.keep_with_next = True
    run = p.add_run()
    inline = run.add_picture(str(path), width=Inches(width_in))
    inline._inline.docPr.set("descr", caption)
    cap = doc.add_paragraph(style="Figure Caption")
    cap.alignment = WD_ALIGN_PARAGRAPH.CENTER
    cap_run = cap.add_run(caption)
    set_run_font(cap_run, size=9, color=MUTED, name=FONT_HEI)


def add_code(doc, text):
    p = doc.add_paragraph()
    p.paragraph_format.left_indent = Cm(0.45)
    p.paragraph_format.right_indent = Cm(0.45)
    p.paragraph_format.space_before = Pt(4)
    p.paragraph_format.space_after = Pt(6)
    p.paragraph_format.line_spacing = 1.05
    ppr = p._p.get_or_add_pPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:fill"), "F5F7F9")
    ppr.append(shd)
    for line_index, line in enumerate(text.strip("\n").splitlines()):
        run = p.add_run(line)
        set_run_font(run, size=8.2, color=RGBColor(0x2B, 0x2F, 0x33), name=FONT_MONO)
        if line_index < len(text.strip("\n").splitlines()) - 1:
            run.add_break()


def add_toc_entry(doc, level, title, page):
    p = doc.add_paragraph()
    p.paragraph_format.left_indent = Cm(0 if level == 1 else 0.65)
    p.paragraph_format.right_indent = Cm(0)
    p.paragraph_format.space_after = Pt(0.3)
    p.paragraph_format.line_spacing = 0.98
    p.paragraph_format.tab_stops.add_tab_stop(
        Cm(15.8), WD_TAB_ALIGNMENT.RIGHT, WD_TAB_LEADER.DOTS
    )
    run = p.add_run(title)
    set_run_font(run, size=9.0 if level == 1 else 8.7, bold=(level == 1), color=INK)
    run = p.add_run("\t" + str(page))
    set_run_font(run, size=8.7, color=INK)


def add_cover(doc):
    logo = extract_logo()
    for _ in range(2):
        doc.add_paragraph()
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.add_run().add_picture(str(logo), width=Cm(8.0))
    p.paragraph_format.space_after = Pt(34)

    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = p.add_run("课程设计报告")
    set_run_font(run, size=27, bold=True, color=BLACK, name=FONT_HEI)
    p.paragraph_format.space_after = Pt(28)

    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = p.add_run("AI智能知识库问答平台")
    set_run_font(run, size=17, bold=True, color=RED, name=FONT_HEI)
    p.paragraph_format.space_after = Pt(34)

    meta = [
        ("课程名称", "Java Web后端开发技术"),
        ("学    院", "示范性软件工程学院"),
        ("授课教师", "丁玺润"),
        ("专业班级", "软工2402"),
        ("项目经理", "张萌萌"),
        ("项目成员", "王瀚、张萌萌、谭朝源"),
    ]
    table = doc.add_table(rows=0, cols=2)
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = False
    for label, value in meta:
        row = table.add_row()
        row.cells[0].width = Cm(3.6)
        row.cells[1].width = Cm(10.0)
        p0 = row.cells[0].paragraphs[0]
        r0 = p0.add_run(label + "：")
        set_run_font(r0, size=11, bold=True, color=BLACK, name=FONT_HEI)
        p1 = row.cells[1].paragraphs[0]
        r1 = p1.add_run(value)
        set_run_font(r1, size=10.8, color=INK)
        for cell in row.cells:
            cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER
            set_cell_margins(cell, top=40, bottom=40, left=60, right=60)

    doc.add_page_break()
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.LEFT
    run = p.add_run("项目成员：")
    set_run_font(run, size=14, bold=True, color=BLACK, name=FONT_HEI)
    p.paragraph_format.space_before = Pt(18)
    add_p(doc, "王瀚（甲）：Java 后端与 RAG 对接", indent=False, after=8)
    add_p(doc, "张萌萌（乙）：数据库设计与调优，项目经理", indent=False, after=8)
    add_p(doc, "谭朝源（丙）：数据库数据与运维", indent=False, after=8)
    for _ in range(12):
        doc.add_paragraph()
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = p.add_run("2026年12月")
    set_run_font(run, size=12, color=INK)


def add_front_matter(doc):
    doc.add_section(WD_SECTION.NEW_PAGE)
    front = doc.sections[-1]
    setup_section(front)
    add_header(front)
    add_footer(front, roman=True)

    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = p.add_run("AI智能知识库问答平台")
    set_run_font(run, size=16, bold=True, color=BLACK, name=FONT_HEI)
    p.paragraph_format.space_before = Pt(10)
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = p.add_run("摘  要")
    set_run_font(run, size=15, bold=True, color=BLACK, name=FONT_HEI)
    p.paragraph_format.space_after = Pt(12)

    add_p(doc, (
        "本项目面向课程知识资料分散、检索效率低和生成式模型容易无依据作答的问题，"
        "设计并实现 AI 智能知识库问答平台。系统选题对应 T57，采用 Vue 3 前端、"
        "Spring Boot 3 后端、MySQL 8 数据库和 FastAPI RAG 服务的前后端分离架构。"
        "平台支持三类角色、文档上传与解析、审核发布、会话问答、回答引用、用户反馈、"
        "操作日志、命中率与拒答率统计。文档主流程包含草稿、处理中、待审核、已发布、"
        "已归档五个状态，并设置处理失败与审核驳回异常分支；所有状态变更由后端状态机"
        "校验并写入操作日志。RAG 服务只在文档审核通过后建立向量索引，提问时按知识库"
        "检索 Top-3 分块，返回引用列表；没有可支撑依据时拒答并生成转人工记录。"
        "数据库采用 15 表、4 个业务域设计，并结合主键分层、索引优化、事务和百万级"
        "数据生成材料，支撑课程项目对数据库设计和运维的考核。"
    ))
    add_p(doc, (
        "后端使用 JWT 认证、BCrypt 密码哈希、拦截器角色校验和资源所有权检查，"
        "覆盖管理员、知识库管理员、普通用户三类权限，防止水平越权。工程按 Controller、"
        "Service、Mapper 分层，使用 Entity、DTO、VO 和统一 Result 响应。文档上传、"
        "分块写入和状态变更采用事务；查询部分包含多表关联、动态条件分页与聚合统计。"
        "截至报告生成时，Java 21 编译、6 个单元测试、Spring Boot 启动、OpenAPI 文档、"
        "未登录拦截、MySQL 隔离库全链路和真实 RAG 问答均已验证；真实回答能够返回引用，"
        "无依据问题能够拒答并生成转人工记录。"
    ), after=8)
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(10)
    run = p.add_run("关键词：")
    set_run_font(run, size=11, bold=True, color=BLACK, name=FONT_HEI)
    run = p.add_run("知识库问答；Spring Boot；MySQL；RAG；JWT；文档状态机")
    set_run_font(run, size=10.5, color=INK)

    doc.add_page_break()
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = p.add_run("AI-Powered Knowledge Base Question Answering Platform")
    set_run_font(run, size=15, bold=True, color=BLACK, name=FONT_EN)
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = p.add_run("Abstract")
    set_run_font(run, size=15, bold=True, color=BLACK, name=FONT_EN)
    p.paragraph_format.space_after = Pt(12)

    add_p(doc, (
        "This project addresses the fragmentation of course knowledge materials, inefficient "
        "information retrieval, and the tendency of large language models to answer without "
        "evidence. The system follows topic T57 and adopts a separated architecture consisting "
        "of a Vue 3 frontend, a Spring Boot 3 backend, MySQL 8, and a FastAPI RAG service. "
        "It provides three role types, document upload and parsing, review and publishing, "
        "session-based question answering, citations, feedback, audit logs, and statistics "
        "for hit and refusal rates."
    ), size=10.5, color=INK)
    add_p(doc, (
        "The document workflow contains five normal states and explicit failure and rejection "
        "branches. Every transition is validated by a backend state machine and recorded with "
        "the operator, time, source state, target state, and remark. A document is indexed by "
        "the RAG service only after approval. During question answering, the service retrieves "
        "the top three chunks within the selected knowledge base, returns citations, and "
        "produces a manual-transfer record when no supporting evidence is available. The "
        "backend uses JWT, BCrypt, interceptor-based role checks, and ownership checks to "
        "reduce privilege-escalation and horizontal-access risks. Java 21 compilation, unit "
        "tests, application startup, OpenAPI exposure, unauthenticated request rejection, "
        "full MySQL integration, and real RAG answering have been verified. The real RAG "
        "answer returns citations, while an unsupported question is refused and recorded "
        "for manual transfer."
    ), size=10.5, color=INK, after=8)
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(10)
    run = p.add_run("Keywords: ")
    set_run_font(run, size=11, bold=True, color=BLACK, name=FONT_EN)
    run = p.add_run("Knowledge Base QA; Spring Boot; MySQL; RAG; JWT; Document Workflow")
    set_run_font(run, size=10.5, color=INK, name=FONT_EN)


def add_toc(doc, page_map):
    doc.add_page_break()
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = p.add_run("目  录")
    set_run_font(run, size=18, bold=True, color=BLACK, name=FONT_HEI)
    p.paragraph_format.space_after = Pt(18)
    for level, title in TOC_ENTRIES:
        add_toc_entry(doc, level, title, page_map.get(title, "—"))


def add_body(doc):
    doc.add_section(WD_SECTION.NEW_PAGE)
    body = doc.sections[-1]
    setup_section(body)
    add_header(body)
    add_footer(body, roman=False, restart=True)

    add_h(doc, 1, "1 引言")
    add_p(doc, (
        "随着课程资料、项目规范、技术文档和答辩材料不断累积，传统按目录浏览或关键词"
        "全文搜索的方式难以快速定位与问题直接相关的内容。生成式大模型可以改善自然语言"
        "交互体验，但若只依赖模型参数知识，容易出现事实遗漏、答非所问或编造依据的问题。"
        "检索增强生成（Retrieval-Augmented Generation，RAG）将外部知识检索与大模型生成"
        "结合，为知识库问答提供了可追溯、可更新的实现路径。"
    ))
    add_p(doc, (
        "本项目选择 T57“AI 智能知识库问答平台”，目标是把文档管理、审核发布、向量检索、"
        "有依据回答、用户反馈和统计分析连成一条可演示的完整业务链。系统不是单纯聊天"
        "页面，而是带有角色权限、文档状态、日志、事务和统计指标的后台业务系统。"
    ))

    add_h(doc, 2, "1.1 项目背景与意义")
    add_p(doc, (
        "软件工程课程项目同时承载 JavaWeb、数据库和 MVVM 前端三门课程的实践要求。"
        "项目需要满足三角色、至少六张业务表、五个状态、异常分支、统计指标、三层后端"
        "结构、JWT 权限、多条件查询和事务等约束。知识库问答平台天然涉及结构化数据、"
        "非结构化文档和生成式模型，能够把数据库设计、后端业务、前端交互与 RAG 技术"
        "放在同一业务场景中，而不是拼接互不相关的功能。"
    ))
    add_p(doc, (
        "从用户价值看，普通用户可以围绕指定知识库提问并查看引用；知识库管理员负责文档"
        "上传、解析、审核、发布与归档；系统管理员负责用户、角色、全局统计和审计。"
        "从教学价值看，项目可以展示状态机、事务、权限、查询优化、百万级数据和向量检索"
        "之间的联系，便于答辩时说明设计取舍。"
    ))

    add_h(doc, 2, "1.2 项目目标与范围")
    add_p(doc, "项目完成后应能观察到以下结果：")
    add_bullet(doc, "三类角色登录后看到不同菜单与可执行操作，越权请求被后端拒绝。")
    add_bullet(doc, "管理员上传文档后，文档经历处理、待审核、发布或驳回，状态日志可查询。")
    add_bullet(doc, "只有已发布文档进入 RAG；普通用户看不到未发布文档。")
    add_bullet(doc, "用户提问后得到回答及引用；没有依据时返回拒答并生成转人工记录。")
    add_bullet(doc, "反馈、操作日志、命中率、拒答率和文档状态分布可统计。")
    add_bullet(doc, "项目能够以 Maven 构建为可执行 JAR，并具备健康检查和接口文档。")
    add_p(doc, (
        "范围边界包括：项目只使用课程范围内的前后端、MySQL、JWT、RAG 和容器化基础能力，"
        "不引入微服务、消息队列、支付或短信等额外业务；模型与向量服务采用本地部署；"
        "数据均为模拟数据，不使用真实个人信息、密码或密钥。"
    ))

    add_h(doc, 2, "1.3 开发环境与团队分工")
    add_table(
        doc,
        ["项目", "配置或说明"],
        [
            ["操作系统", "Windows 11"],
            ["Java", "JDK 21"],
            ["后端", "Spring Boot 3.3.5、MyBatis-Plus 3.5.9、Maven"],
            ["数据库", "MySQL 8.0.27、InnoDB、utf8mb4"],
            ["前端", "Vue 3、Vite、Vue Router"],
            ["RAG", "FastAPI、ChromaDB、Ollama、qwen:4b、nomic-embed-text"],
            ["文档与接口", "Knife4j、OpenAPI 3、Apache PDFBox"],
        ],
        [3.4, 12.4],
        caption="表 1-1 开发环境",
    )
    add_table(
        doc,
        ["角色", "主要职责", "本报告对应内容"],
        [
            ["甲", "Spring Boot 业务、中间件、JWT 权限、文档状态机、RAG 对接", "后端与系统集成"],
            ["乙", "15 表设计、索引与 EXPLAIN、事务、并发、ER 图", "数据库设计与调优"],
            ["丙", "百万数据、存储过程与触发器、binlog、主从复制", "数据与运维"],
        ],
        [2.0, 9.4, 4.4],
        caption="表 1-2 团队分工",
    )

    add_h(doc, 1, "2 相关技术")
    add_h(doc, 2, "2.1 Vue 3 与 MVVM")
    add_p(doc, (
        "前端采用 Vue 3 组合式 API，页面状态由响应式数据驱动，视图根据状态自动更新，"
        "符合 MVVM 中数据与视图分离的思想。现有工程包含聊天、上传和文档列表三个路由。"
        "聊天页面维护会话列表、消息列表、选中状态和流式回答状态；上传页面负责选择文件"
        "和展示结果；文档列表页面负责查询与清空知识库。前后端分离后，前端通过 HTTP 和"
        "JWT 与 Spring Boot 交互，展示数据以数据库和 RAG 返回结果为准。"
    ))
    add_h(doc, 2, "2.2 Spring Boot 3 与 MyBatis-Plus")
    add_p(doc, (
        "Spring Boot 通过起步依赖简化 Web、参数校验、JSON 序列化和内嵌 Tomcat 配置。"
        "后端按 Controller、Service、Mapper 分层：Controller 负责协议转换和参数校验，"
        "Service 承载权限、状态机、事务和业务规则，Mapper 负责 SQL 与数据映射。"
        "MyBatis-Plus 提供通用 CRUD 和分页能力，复杂多表查询使用 XML 动态 SQL，"
        "既减少重复代码，又能保留对索引和执行计划的可控性。"
    ))
    add_h(doc, 2, "2.3 MySQL 8 与事务机制")
    add_p(doc, (
        "MySQL 8 使用 InnoDB 存储引擎，支持事务、行级锁、MVCC 和外键。系统使用 15 张表"
        "覆盖用户角色、知识库、问答和辅助域；小表使用自增 BIGINT，流水型大表使用雪花 ID。"
        "文档、分块、会话、消息和日志等写操作通过事务保证原子性；索引设计围绕按会话拉取"
        "消息、按用户查询会话、关键词搜索文档和按时间统计等高频查询展开。"
    ))
    add_h(doc, 2, "2.4 JWT、BCrypt 与拦截器")
    add_p(doc, (
        "用户密码使用 BCrypt 加盐哈希存储，数据库中不保存明文。登录成功后由后端签发 JWT，"
        "客户端在 Authorization 请求头中携带 Bearer Token。JWT 拦截器校验签名和有效期，"
        "重新读取用户状态与角色；角色拦截器读取接口上的权限注解，拒绝无权限调用。"
        "业务层还会校验会话、文档、知识库归属，防止仅修改 URL 中的资源 ID 就访问他人数据。"
    ))
    add_h(doc, 2, "2.5 RAG 与向量检索")
    add_p(doc, (
        "RAG 的核心是先从外部知识库检索相关资料，再将资料作为上下文交给大模型生成回答。"
        "本项目使用 Ollama 的 qwen:4b 作为对话模型，nomic-embed-text 生成向量，ChromaDB"
        "保存分块向量。FastAPI 服务对文档进行解析、分块和入库；Java 后端只在文档审核通过后"
        "触发入库，并在提问时把知识库 ID、问题和最近对话历史发送给 RAG 服务。"
    ))

    add_h(doc, 1, "3 需求分析")
    add_h(doc, 2, "3.1 角色与权限需求")
    add_table(
        doc,
        ["角色", "核心权限", "典型禁止操作"],
        [
            ["ADMIN", "用户与角色管理、所有知识库与文档、全局统计、审计日志", "不能绕过审核直接修改状态"],
            ["KB_ADMIN", "维护本人知识库、分类、文档上传、审核、发布、归档", "不能访问他人会话，不能管理全局用户"],
            ["USER", "查看已发布文档、创建会话、提问、反馈", "不能查看未发布文档或他人会话"],
        ],
        [2.2, 8.5, 5.0],
        caption="表 3-1 角色权限",
    )
    add_h(doc, 2, "3.2 功能需求")
    add_table(
        doc,
        ["模块", "需求", "验收观察点"],
        [
            ["认证", "注册、登录、当前用户", "密码不可明文；Token 过期返回 401"],
            ["文档", "上传、解析、分块、查询、审核、归档", "非法状态流转返回 409 业务码"],
            ["问答", "创建会话、提问、引用、拒答", "回答可追溯；无依据生成转人工记录"],
            ["反馈", "对回答评分和评论", "只能评价自己会话中的消息"],
            ["统计", "文档状态、提问量、命中率、拒答率", "管理员可按时间查看聚合结果"],
            ["审计", "关键操作写入日志", "记录处理人、时间、目标和备注"],
        ],
        [2.4, 7.2, 6.1],
        caption="表 3-2 功能需求",
    )
    add_h(doc, 2, "3.3 文档状态与异常分支")
    add_p(doc, (
        "文档主流程为草稿、处理中、待审核、已发布、已归档五个状态。上传后系统先解析并"
        "写入分块，随后进入待审核；知识库管理员可通过或驳回。解析或索引异常时进入失败状态，"
        "上传人可重试。审核驳回回到草稿。每次流转必须通过状态机，数据库只接受合法目标状态。"
    ))
    add_figure(doc, "document-workflow.png", "图 3-1 文档主流程与异常分支", 6.0)
    add_h(doc, 2, "3.4 非功能需求")
    add_bullet(doc, "安全性：BCrypt、JWT、角色校验、资源所有权校验、错误信息不泄露敏感配置。")
    add_bullet(doc, "一致性：文档与分块写入使用事务，状态与日志同事务提交。")
    add_bullet(doc, "可维护性：三层结构、DTO/VO、统一响应与异常处理、配置环境变量外置。")
    add_bullet(doc, "性能：核心查询使用索引；分页限制最大条数；RAG 只检索 Top-3 分块。")
    add_bullet(doc, "可观测性：健康检查、操作日志、文档状态统计、命中率与拒答率。")

    add_h(doc, 1, "4 系统总体设计")
    add_h(doc, 2, "4.1 系统总体架构")
    add_p(doc, (
        "系统由浏览器前端、Spring Boot 业务后端、MySQL 关系库、FastAPI RAG 服务、"
        "ChromaDB 向量库和 Ollama 模型组成。前端仅访问 Spring Boot；Spring Boot 负责认证、"
        "权限、状态机、事务、数据持久化和审计，并在审核发布或提问时调用 RAG 服务。"
        "这种结构避免前端直接信任向量服务，也让 JWT 与数据库权限统一落在业务后端。"
    ))
    add_figure(doc, "architecture.png", "图 4-1 系统总体架构", 6.1)
    add_h(doc, 2, "4.2 模块划分")
    add_table(
        doc,
        ["模块", "关键类/文件", "职责"],
        [
            ["认证权限", "JwtService、JwtAuthInterceptor、RoleInterceptor", "登录签发、Token 校验、角色控制"],
            ["文档", "DocumentService、DocumentStateMachine、TextChunker", "上传解析、状态流转、分块"],
            ["问答", "ChatService、RagClient", "会话校验、RAG 调用、消息与引用落库"],
            ["知识库", "KnowledgeBaseService、CategoryService、TagService", "基础数据维护与归属检查"],
            ["反馈统计", "FeedbackService、StatsService", "评价、聚合指标和趋势"],
            ["审计", "OperationLogService", "状态变更、拒答、转人工和运维日志"],
        ],
        [2.5, 8.0, 5.2],
        caption="表 4-1 后端模块划分",
    )
    add_h(doc, 2, "4.3 核心业务流程")
    add_p(doc, (
        "知识入库阶段：KB_ADMIN 上传文件，后端校验文件类型和知识库归属，保存原始文件，"
        "解析 PDF/TXT/MD，按 800 字符、100 字符重叠分块，写入 document 与 document_chunk，"
        "记录状态和日志，提交审核。审核通过后，后端把原始文件、doc_id、kb_id 和标题传给"
        "RAG；RAG 分块向量化并写入 ChromaDB，失败则返回明确错误。"
    ))
    add_p(doc, (
        "问答阶段：USER 创建绑定知识库的会话，后端校验会话所有权，保存用户问题并写 ASK 日志，"
        "调用 RAG。RAG 在指定 kb_id 内检索 Top-3 分块，存在依据时生成回答并返回引用；"
        "无依据时返回拒答标记。后端保存助手消息、引用文档 ID、延迟时间，并写 ANSWERED、"
        "REFUSAL 或 TRANSFER_MANUAL 日志。"
    ))
    add_figure(doc, "rag-flow.png", "图 4-2 RAG 入库、问答与拒答流程", 6.0)
    add_h(doc, 2, "4.4 接口设计")
    add_p(doc, (
        "接口采用 REST 风格，统一前缀为 /api，统一返回 Result，包含 code、message、data"
        "和 timestamp。登录、注册和健康检查为白名单；其余接口经 JWT 拦截器后进入角色"
        "和业务校验。当前控制器共提供 40 个接口，覆盖认证、用户、知识库、分类、标签、"
        "文档、会话、问答、反馈、统计和运维查询。"
    ))
    add_table(
        doc,
        ["模块", "主要接口", "数量"],
        [
            ["认证/用户", "/api/auth/*、/api/users/*、/api/roles", "8"],
            ["知识库基础数据", "/api/kbs/*、/api/categories/*、/api/tags/*", "11"],
            ["文档", "/api/documents、upload、review、archive、retry", "9"],
            ["会话与问答", "/api/sessions/*、/api/chat/ask", "6"],
            ["反馈/统计/运维", "/api/feedback、/api/stats/*、/api/ops/logs", "5"],
            ["健康检查", "/api/health", "1"],
        ],
        [3.4, 10.3, 2.2],
        caption="表 4-2 接口模块概览",
    )

    add_h(doc, 1, "5 数据库设计")
    add_h(doc, 2, "5.1 数据模型与表结构")
    add_p(doc, (
        "数据库名称为 ai_kb_qa，共 15 张表，按四个域组织。用户角色域包含 sys_user、"
        "sys_role、sys_user_role；知识库域包含 knowledge_base、category、tag、document、"
        "document_chunk、document_tag；问答域包含 chat_session、chat_message、qa_pair；"
        "辅助域包含 favorite、feedback、operation_log。小表使用自增 BIGINT，文档、分块、"
        "会话、消息、日志和问答对使用应用层雪花 ID。"
    ))
    add_table(
        doc,
        ["数据域", "表", "作用"],
        [
            ["用户角色", "sys_user / sys_role / sys_user_role", "账号、角色、授权关系"],
            ["知识库", "knowledge_base / category / tag", "知识库、分类和标签"],
            ["知识库", "document / document_chunk / document_tag", "文档、分块和标签关联"],
            ["问答", "chat_session / chat_message / qa_pair", "会话、消息和标准问答对"],
            ["辅助", "favorite / feedback / operation_log", "收藏、反馈和操作日志"],
        ],
        [2.4, 7.2, 5.7],
        caption="表 5-1 数据域与主要表",
    )
    add_p(doc, (
        "外键采用分层策略：用户角色关联、文档标签、收藏和反馈等小表使用物理外键和级联；"
        "消息、日志、分块等大表使用逻辑外键，避免批量导入时逐行校验和跨库无法建外键的问题。"
        "文档表通过 chunk_count、document_chunk 通过 kb_id、chat_message 通过 ref_doc_ids"
        "进行有限反范式，以减少 COUNT、JOIN 和引用查询成本。"
    ))
    add_h(doc, 2, "5.2 索引与查询优化")
    add_p(doc, (
        "乙的数据库交付包含优化前/后 EXPLAIN 对比。高频查询及对应索引如下：按会话拉消息"
        "使用 (session_id, created_at DESC)；按用户查会话使用 (user_id, status, updated_at DESC)；"
        "文档关键词检索使用 ngram 全文索引；按时间统计使用 created_at 索引。Java 后端新增"
        "idx_doc_workflow(kb_id, status, deleted, created_at)，服务文档审核列表和状态统计。"
    ))
    add_p(doc, (
        "深分页演示使用雪花 ID 作为游标，例如 WHERE message_id < :lastId ORDER BY message_id"
        " DESC LIMIT 10，避免 LIMIT 1000000,10 扫描大量无用行。多条件文档分页使用 XML 动态"
        " SQL，仅按传入参数追加 kb_id、category_id、status、uploader_id、keyword 和时间范围条件。"
    ))
    add_h(doc, 2, "5.3 事务与一致性")
    add_p(doc, (
        "上传文档时，document 与 document_chunk 的写入必须原子完成；删除会话时需要先获取"
        "消息 ID 清理反馈，再删除消息和会话；问答落库时需要同时写消息、更新会话活跃时间和"
        "操作日志。以上操作均使用事务。外部 RAG 调用不放在长时间数据库事务中，先完成外部"
        "调用，再提交状态和日志，减少长事务和锁持有时间。"
    ))
    add_h(doc, 2, "5.4 数据生成与运维")
    add_p(doc, (
        "丙的交付使用 SQL 递归 CTE 和 Java 多线程 JDBC 两种方式生成约 123 万条数据，其中"
        "chat_message 单表 100 万条，operation_log 20 万条。另提供删除文档触发器、热度"
        "重算存储过程、binlog 按时间点恢复和主从复制文档。Java 后端通过索引、分页和游标"
        "查询与这些数据结构衔接，避免直接加载百万级消息到内存。"
    ))

    add_h(doc, 1, "6 系统实现")
    add_h(doc, 2, "6.1 后端工程结构")
    add_p(doc, (
        "后端根包为 com.dingxirun.kbqa，包含 common、config、controller、document、dto、"
        "entity、integration.rag、mapper、security、service 和 vo。全局异常处理将参数校验、"
        "业务异常、重复键和系统异常转换为统一响应；错误码区分 400、401、403、404、409、"
        "422、502 和 500，便于前端和测试集合判断。"
    ))
    add_code(doc, """
Controller  →  Service  →  Mapper  →  MySQL
     │            │
     │            ├─ 状态机与事务
     │            ├─ 资源归属校验
     │            └─ RAG 客户端
     └─ 参数校验、统一 Result
""")
    add_h(doc, 2, "6.2 认证与权限")
    add_p(doc, (
        "注册时校验用户名唯一性，BCrypt 生成密码哈希并分配 USER 角色。登录校验账号状态和"
        "密码后签发 JWT，claims 中包含用户 ID、用户名和角色。JwtAuthInterceptor 每次请求"
        "重新查询用户状态和角色，避免停用账号或角色变更后旧 Token 继续生效。"
    ))
    add_p(doc, (
        "角色拦截器读取 @RequireRole 注解，仅 ADMIN 可访问用户和运维接口；ADMIN 或 KB_ADMIN"
        "可管理知识库和文档；普通用户只能访问已发布文档、自己的会话和反馈。会话服务在每次"
        "按 ID 读取或删除时校验 session.user_id，有效防止水平越权。"
    ))
    add_h(doc, 2, "6.3 文档上传与审核")
    add_p(doc, (
        "DocumentService 接收 MultipartFile，限制 PDF/TXT/MD 和 20MB。文件保存到独立目录，"
        "PDFBox 提取正文，TextChunker 进行 800/100 分块。文档和分块在同一事务内写入，"
        "DocumentStateMachine 只允许合法状态转换。审核通过时 RagClient 上传原始文件并"
        "返回分块数；归档和删除时调用 RAG 文档级删除接口。"
    ))
    add_code(doc, """
case DRAFT          -> EnumSet.of(PROCESSING, PENDING_REVIEW)
case PROCESSING     -> EnumSet.of(PENDING_REVIEW, DRAFT, FAILED)
case PENDING_REVIEW -> EnumSet.of(PUBLISHED, DRAFT, FAILED)
case PUBLISHED      -> EnumSet.of(ARCHIVED)
case FAILED         -> EnumSet.of(PENDING_REVIEW)
""")
    add_h(doc, 2, "6.4 RAG 问答与拒答")
    add_p(doc, (
        "RAG 改造版增加 POST /chat/ask。Java 后端将会话 ID、知识库 ID、问题和最近历史传给"
        "RAG；RAG 按 kb_id 过滤后检索 Top-3 分块，构造只允许依据知识库回答的提示词。"
        "若结果为空或模型明确表示资料不足，则返回 grounded=false、空引用和固定拒答文案。"
        "Java 后端收到拒答后写 REFUSAL 和 TRANSFER_MANUAL 日志，并把日志 ID 作为人工工单号。"
    ))
    add_code(doc, """
{
  "answer": "知识库中暂未找到可支撑回答的内容，建议转人工处理。",
  "grounded": false,
  "citations": [],
  "latencyMs": 386,
  "manualTicketId": 9500000000000000611
}
""")
    add_h(doc, 2, "6.5 反馈、日志与统计")
    add_p(doc, (
        "反馈接口校验目标消息属于当前用户会话，评分限制为 1 至 5，重复反馈返回 409。"
        "OperationLogService 统一记录 LOGIN、UPLOAD_DOC、SUBMIT_REVIEW、PUBLISH_DOC、"
        "REJECT_DOC、ASK、REFUSAL、TRANSFER_MANUAL 等操作。StatsService 通过聚合查询返回"
        "用户数、知识库数、文档数、待审核数、会话数、消息数、今日提问、今日拒答、命中率"
        "和拒答率，并提供每日趋势与文档状态分布。"
    ))
    add_h(doc, 2, "6.6 前端与后端衔接")
    add_p(doc, (
        "前端已重构为深色知识工作台，使用统一 API 客户端连接 Spring Boot 8080，并把 JWT"
        "保存在本地会话中。登录页提供三类演示账号，工作台展示检索入口、发布链路和关键指标；"
        "聊天页支持历史会话、消息流、复制回答、反馈、引用卡片和拒答转人工提示；文档库提供"
        "筛选、分页、正文与分块详情；上传页完成拖放、元数据、标签和提交审核；审核中心支持"
        "通过或驳回；统计和用户管理按角色显示。移动端使用抽屉导航和表单优先布局。"
    ))
    add_figure(doc, "frontend-workspace.png", "图 6-1 重构后的知识工作台（桌面与移动端）", 6.15)

    add_h(doc, 1, "7 测试与结果")
    add_h(doc, 2, "7.1 单元测试与构建")
    add_p(doc, (
        "后端使用 JDK 21 和 Maven 完成编译打包。单元测试覆盖文档状态机、非法状态拒绝、"
        "失败重试、空文本、短文和长文重叠分块。测试命令为 mvn test，结果为 6 个测试全部通过。"
        "mvn package 生成的 Spring Boot 可执行 JAR 位于 backend/target。"
    ))
    add_table(
        doc,
        ["检查项", "命令/方式", "结果"],
        [
            ["编译打包", "mvn -DskipTests package", "BUILD SUCCESS"],
            ["单元测试", "mvn test", "6 tests, 0 failures, 0 errors"],
            ["Java 版本", "java -version", "Java 21.0.13"],
            ["全链路验收", "verify_a.ps1 -RagEnabled -Force", "VERIFY_A_PASS"],
            ["真实 RAG", "qwen:4b + ChromaDB", "grounded=true，引用非空"],
            ["前端构建", "npm run build", "Vite build 成功"],
        ],
        [4.2, 7.0, 4.7],
        caption="表 7-1 构建与单元测试",
    )
    add_h(doc, 2, "7.2 接口冒烟测试")
    add_p(doc, (
        "使用故意无效的数据库配置启动应用，验证 Spring 上下文、Tomcat、拦截器和 OpenAPI"
        "均可初始化。健康检查返回 HTTP 200，OpenAPI 文档返回 HTTP 200，未携带 Token"
        "访问 /api/auth/me 返回 HTTP 401。前端另在 1440、1024、768、390 和 320 宽度下检查"
        "登录、工作台、问答、文档库、上传、审核、统计和用户管理，页面级错误为 0，"
        "并实际完成会话提问、拒答转人工、上传文档和审核发布。"
    ))
    add_h(doc, 2, "7.3 功能测试设计")
    add_table(
        doc,
        ["场景", "输入/操作", "预期结果"],
        [
            ["主流程", "KB_ADMIN 上传并审核，USER 提问", "回答返回引用，消息和日志落库"],
            ["非法状态", "直接审核草稿文档", "返回 409，状态不变"],
            ["越权", "USER 调用 /api/users 或读他人会话", "返回 403"],
            ["无依据", "提问知识库不存在的内容", "grounded=false，生成转人工记录"],
            ["重复反馈", "同一用户重复评价同一消息", "返回 409"],
            ["Token 过期", "使用无效或过期 Token", "返回 401"],
        ],
        [2.5, 7.5, 5.8],
        caption="表 7-2 功能与异常测试",
    )
    add_h(doc, 2, "7.4 全链路联调结果")
    add_p(doc, (
        "在 MySQL 8.0.27 的隔离库 ai_kb_qa_verify 上执行 schema、索引、状态补丁和种子数据，"
        "随后启动 Spring Boot、Ollama、nomic-embed-text、qwen:4b 与 ChromaDB 完成全链路验收。"
        "三角色登录、403 越权拒绝、会话创建、无依据拒答、转人工、反馈、统计、文档上传、"
        "提交审核和审核发布全部通过，验收脚本最终输出 VERIFY_A_PASS。"
    ))
    add_p(doc, (
        "真实 RAG 问答提出问题“自动验收入库文档中，知识库主流程包括哪些步骤？”，模型回答"
        "“知识库验收文档中，知识库主流程包括上传、审核发布、提问、回答和反馈。”，接口"
        "返回 grounded=true、非空引用文档 ID，实测延迟 394ms。无依据问题返回“知识库中"
        "暂未找到可支撑回答的内容”，同时生成 REFUSAL 与 TRANSFER_MANUAL 日志。"
    ))
    add_figure(doc, "swagger.png", "图 7-1 Knife4j 接口文档与接口统计", 4.4)

    add_h(doc, 1, "8 总结与展望")
    add_p(doc, (
        "本项目围绕 AI 知识库问答场景，完成了从数据库、后端、前端到 RAG 服务的整体设计。"
        "甲的后端部分重点解决了 JWT 认证、三角色权限、文档状态机、上传分块、审核发布、"
        "RAG 对接、拒答转人工、反馈统计和统一异常处理。系统设计把“只基于已发布文档回答”"
        "作为核心约束，通过审核后再索引、文档级向量删除、引用返回和无依据拒答形成完整闭环。"
    ))
    add_p(doc, (
        "项目的工程价值不只在于聊天界面，而在于状态、权限、事务与数据一致性。文档不经过"
        "审核不能进入问答；普通用户无法通过修改 ID 越权；状态流转和日志必须同时提交；"
        "RAG 不可用时后端能够明确失败，而不是返回伪成功。上述规则使系统具备可演示、可审计"
        "和可解释的特点。"
    ))
    add_p(doc, (
        "后续工作包括：进一步评估向量召回阈值和引用质量；为上传、问答和反馈增加更细粒度的限流；完善"
        "Docker 多阶段构建与 compose 编排；按评分表录制答辩视频并整理个人贡献、AI 使用说明"
        "和 Git 提交证据。"
    ))
    add_bullet(doc, "部署：将 Spring Boot、MySQL、FastAPI、Ollama 和 ChromaDB 编排为一键启动的 Compose 环境。")
    add_bullet(doc, "质量评估：建立问题、标准答案和引用文档评测集，量化命中率与拒答率。")
    add_bullet(doc, "演示：按登录、上传审核、RAG 问答、拒答转人工和统计的顺序录制 2 分钟视频。")
    add_bullet(doc, "提交：补齐贡献表、学号、Git 提交数和 tag，冻结答辩版本。")

    add_h(doc, 1, "参考文献", page_break=True)
    references = [
        "[1] Spring Boot Reference Documentation, version 3.3.x, 2024.",
        "[2] MyBatis-Plus Documentation, 3.5.x, https://baomidou.com/.",
        "[3] Oracle. MySQL 8.0 Reference Manual, 2024.",
        "[4] JJWT Documentation, 0.12.x, https://github.com/jwtk/jjwt.",
        "[5] Lewis P, Perez E, Piktus A, et al. Retrieval-Augmented Generation for Knowledge-Intensive NLP Tasks. NeurIPS, 2020.",
        "[6] Vue.js Documentation, https://vuejs.org/.",
        "[7] OWASP. JSON Web Token for Java Cheat Sheet.",
        "[8] Chroma Documentation, https://docs.trychroma.com/.",
        "[9] 2026-2027-1 期末综合项目共用选题库与 JavaWeb 期末考查方案（内部课程资料）.",
    ]
    for ref in references:
        p = doc.add_paragraph()
        p.paragraph_format.left_indent = Cm(0.6)
        p.paragraph_format.first_line_indent = Cm(-0.6)
        p.paragraph_format.line_spacing = 1.25
        p.paragraph_format.space_after = Pt(4)
        run = p.add_run(ref)
        set_run_font(run, size=9, color=INK, name=FONT_EN)


def build(page_map):
    doc = Document(TEMPLATE)
    clear_body(doc)
    init_styles(doc)
    first = doc.sections[0]
    setup_section(first)
    clear_header_footer(first)
    add_cover(doc)
    add_front_matter(doc)
    add_toc(doc, page_map)
    add_body(doc)
    doc.core_properties.title = "AI智能知识库问答平台课程设计报告"
    doc.core_properties.subject = "Java Web 后端开发技术期末综合项目"
    doc.core_properties.author = "丁玺润小组"
    doc.core_properties.keywords = "RAG, Spring Boot, MySQL, JWT, Knowledge Base"
    doc.save(OUTPUT)


def convert_pdf(source: Path, output_dir: Path):
    subprocess.run(
        [str(SOFFICE), "--headless", "--convert-to", "pdf", "--outdir", str(output_dir), str(source)],
        check=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        timeout=180,
    )
    return output_dir / (source.stem + ".pdf")


def analyze_page_numbers(pdf_path: Path):
    pdf = fitz.open(pdf_path)
    texts = [page.get_text("text") for page in pdf]
    body_start = None
    for index, text in enumerate(texts):
        if "第 1 页" in text and "1 引言" in text:
            body_start = index
            break
    if body_start is None:
        raise RuntimeError("Could not identify body start page in rendered PDF")
    page_map = {}
    for _, title in TOC_ENTRIES:
        key = " ".join(title.split())
        for index in range(body_start, len(texts)):
            normalized = " ".join(texts[index].split())
            if key in normalized:
                page_map[title] = index - body_start + 1
                break
        if title not in page_map:
            page_map[title] = "—"
    pdf.close()
    return page_map, body_start


def main():
    ASSETS.mkdir(parents=True, exist_ok=True)
    mapping_file = BASE / "toc_pages.json"
    page_map = {}
    if mapping_file.exists():
        page_map = json.loads(mapping_file.read_text(encoding="utf-8"))

    build(page_map)
    with tempfile.TemporaryDirectory(prefix="ai-kb-report-") as tmp:
        temp_pdf = convert_pdf(OUTPUT, Path(tmp))
        calculated, body_start = analyze_page_numbers(temp_pdf)
        mapping_file.write_text(
            json.dumps(calculated, ensure_ascii=False, indent=2),
            encoding="utf-8",
        )
        print("first-pass pages:", len(fitz.open(temp_pdf)), "body starts at PDF page:", body_start + 1)

    build(calculated)
    temp_pdf = convert_pdf(OUTPUT, OUTPUT.parent)
    if temp_pdf != PDF_OUTPUT:
        shutil.copy2(temp_pdf, PDF_OUTPUT)
        temp_pdf.unlink(missing_ok=True)
    final_pages = len(fitz.open(PDF_OUTPUT))
    print(f"generated: {OUTPUT}")
    print(f"pdf: {PDF_OUTPUT} ({final_pages} pages)")


if __name__ == "__main__":
    main()
