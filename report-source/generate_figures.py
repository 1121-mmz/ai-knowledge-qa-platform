from pathlib import Path

import matplotlib
import matplotlib.pyplot as plt
from matplotlib.font_manager import FontProperties
from matplotlib.patches import FancyArrowPatch, FancyBboxPatch

matplotlib.use("Agg")

BASE = Path(__file__).resolve().parent
ASSETS = BASE / "assets"
ASSETS.mkdir(parents=True, exist_ok=True)

FONT = FontProperties(fname=r"C:\Windows\Fonts\msyh.ttc", size=11)
FONT_SMALL = FontProperties(fname=r"C:\Windows\Fonts\msyh.ttc", size=9.5)
FONT_BOLD = FontProperties(fname=r"C:\Windows\Fonts\msyhbd.ttc", size=11)

INK = "#1F2937"
MUTED = "#5F6B7A"
BLUE = "#2F5D8A"
TEAL = "#24756D"
AMBER = "#A9691A"
RED = "#A43E3E"
FILL_BLUE = "#EAF1F7"
FILL_TEAL = "#EAF5F2"
FILL_AMBER = "#FAF1E4"
FILL_GRAY = "#F3F5F7"
EDGE = "#C9D1D9"


def box(ax, x, y, w, h, text, fill=FILL_GRAY, edge=EDGE, color=INK, font=FONT):
    patch = FancyBboxPatch(
        (x, y),
        w,
        h,
        boxstyle="round,pad=0.012,rounding_size=0.025",
        linewidth=1.1,
        edgecolor=edge,
        facecolor=fill,
    )
    ax.add_patch(patch)
    ax.text(x + w / 2, y + h / 2, text, ha="center", va="center",
            fontproperties=font, color=color, linespacing=1.45)


def arrow(ax, start, end, text=None, color=MUTED, dashed=False):
    patch = FancyArrowPatch(
        start,
        end,
        arrowstyle="-|>",
        mutation_scale=12,
        linewidth=1.2,
        color=color,
        connectionstyle="arc3,rad=0",
        linestyle="--" if dashed else "-",
    )
    ax.add_patch(patch)
    if text:
        mx = (start[0] + end[0]) / 2
        my = (start[1] + end[1]) / 2
        ax.text(mx, my + 0.035, text, ha="center", va="bottom",
                fontproperties=FONT_SMALL, color=MUTED)


def architecture():
    fig, ax = plt.subplots(figsize=(12, 6.6), dpi=220)
    ax.set_xlim(0, 1)
    ax.set_ylim(0, 1)
    ax.axis("off")

    box(ax, 0.03, 0.50, 0.18, 0.22,
        "浏览器前端\nVue 3 + MVVM\n路由 / 会话 / 上传", FILL_BLUE, BLUE, BLUE, FONT_BOLD)
    box(ax, 0.28, 0.39, 0.36, 0.39,
        "Spring Boot 3 后端\n\nJWT 认证与角色拦截\n文档状态机与事务\n多条件分页与统计",
        "#F7F9FB", BLUE, INK, FONT_BOLD)

    box(ax, 0.72, 0.48, 0.23, 0.22,
        "FastAPI RAG 服务\n检索增强生成\n引用 / 拒答标记", FILL_TEAL, TEAL, TEAL, FONT_BOLD)
    box(ax, 0.75, 0.82, 0.17, 0.10, "Ollama 本地模型", FILL_TEAL, TEAL)
    box(ax, 0.76, 0.22, 0.16, 0.13, "ChromaDB\n向量索引", FILL_TEAL, TEAL)

    box(ax, 0.28, 0.10, 0.24, 0.16,
        "MySQL 8\naï_kb_qa / 15 表".replace("aï", "ai"), FILL_AMBER, AMBER, AMBER, FONT_BOLD)
    box(ax, 0.56, 0.10, 0.15, 0.16, "文件存储\n原始文档", FILL_GRAY, EDGE)
    box(ax, 0.72, 0.07, 0.23, 0.10, "Docker 运行环境", "#F8F2F1", RED, RED)

    arrow(ax, (0.21, 0.61), (0.28, 0.61))
    arrow(ax, (0.40, 0.39), (0.40, 0.27))
    arrow(ax, (0.64, 0.59), (0.72, 0.59))
    arrow(ax, (0.84, 0.78), (0.84, 0.82))
    arrow(ax, (0.84, 0.48), (0.84, 0.35))
    arrow(ax, (0.56, 0.18), (0.72, 0.12), dashed=True)
    ax.text(0.245, 0.65, "HTTPS / JSON", ha="center", va="bottom",
            fontproperties=FONT_SMALL, color=MUTED)
    ax.text(0.33, 0.32, "MyBatis-Plus", ha="center", va="bottom",
            fontproperties=FONT_SMALL, color=MUTED)
    ax.text(0.68, 0.64, "审核后入库 / 问答", ha="center", va="bottom",
            fontproperties=FONT_SMALL, color=MUTED)
    ax.text(0.825, 0.80, "生成", ha="center", va="center", rotation=90,
            fontproperties=FONT_SMALL, color=MUTED)
    ax.text(0.825, 0.415, "召回", ha="center", va="center", rotation=90,
            fontproperties=FONT_SMALL, color=MUTED)
    ax.text(0.625, 0.14, "文件落盘", ha="center", va="bottom",
            fontproperties=FONT_SMALL, color=MUTED)

    ax.text(0.5, 0.965, "系统总体架构", ha="center", va="center",
            fontproperties=FontProperties(fname=r"C:\Windows\Fonts\msyhbd.ttc", size=16),
            color=INK)
    fig.savefig(ASSETS / "architecture.png", bbox_inches="tight", facecolor="white")
    plt.close(fig)


def state_machine():
    fig, ax = plt.subplots(figsize=(11.6, 5.2), dpi=220)
    ax.set_xlim(0, 1)
    ax.set_ylim(0, 1)
    ax.axis("off")

    box(ax, 0.04, 0.48, 0.15, 0.14, "草稿\n0", FILL_GRAY, EDGE, INK, FONT_BOLD)
    box(ax, 0.27, 0.48, 0.15, 0.14, "处理中\n2", FILL_BLUE, BLUE, BLUE, FONT_BOLD)
    box(ax, 0.50, 0.48, 0.16, 0.14, "待审核\n4", FILL_AMBER, AMBER, AMBER, FONT_BOLD)
    box(ax, 0.74, 0.48, 0.15, 0.14, "已发布\n1", FILL_TEAL, TEAL, TEAL, FONT_BOLD)
    box(ax, 0.74, 0.17, 0.15, 0.13, "已归档\n5", FILL_GRAY, EDGE, INK, FONT_BOLD)
    box(ax, 0.27, 0.17, 0.15, 0.13, "处理失败\n3", "#F8EAEA", RED, RED, FONT_BOLD)

    arrow(ax, (0.19, 0.55), (0.27, 0.55))
    arrow(ax, (0.42, 0.55), (0.50, 0.55))
    arrow(ax, (0.66, 0.55), (0.74, 0.55))
    arrow(ax, (0.815, 0.48), (0.815, 0.30))
    arrow(ax, (0.345, 0.48), (0.345, 0.30))
    arrow(ax, (0.385, 0.24), (0.385, 0.48))
    ax.text(0.23, 0.64, "提交", ha="center", va="bottom", fontproperties=FONT_SMALL, color=MUTED)
    ax.text(0.46, 0.64, "解析分块", ha="center", va="bottom", fontproperties=FONT_SMALL, color=MUTED)
    ax.text(0.70, 0.64, "审核通过", ha="center", va="bottom", fontproperties=FONT_SMALL, color=MUTED)
    ax.text(0.83, 0.39, "归档", ha="center", va="center", rotation=90,
            fontproperties=FONT_SMALL, color=MUTED)
    ax.text(0.325, 0.39, "解析失败", ha="center", va="center", rotation=90,
            fontproperties=FONT_SMALL, color=MUTED)
    ax.text(0.405, 0.39, "重试", ha="center", va="center", rotation=90,
            fontproperties=FONT_SMALL, color=MUTED)

    ax.text(0.5, 0.88, "文档主流程与异常分支", ha="center", va="center",
            fontproperties=FontProperties(fname=r"C:\Windows\Fonts\msyhbd.ttc", size=16),
            color=INK)
    ax.text(0.5, 0.78,
            "审核驳回回到草稿；每次流转写入 operation_log（处理人、时间、原状态、目标状态、备注）",
            ha="center", va="center", fontproperties=FONT, color=MUTED)
    fig.savefig(ASSETS / "document-workflow.png", bbox_inches="tight", facecolor="white")
    plt.close(fig)


def rag_flow():
    fig, ax = plt.subplots(figsize=(11.8, 5.8), dpi=220)
    ax.set_xlim(0, 1)
    ax.set_ylim(0, 1)
    ax.axis("off")

    steps = [
        (0.04, 0.66, "上传文档", "PDF / TXT / MD"),
        (0.28, 0.66, "解析与分块", "MySQL 保存文档、分块"),
        (0.52, 0.66, "审核发布", "仅发布文档进入 RAG"),
        (0.76, 0.66, "向量入库", "ChromaDB + 向量模型"),
    ]
    for x, y, title, sub in steps:
        box(ax, x, y, 0.15, 0.16, title, FILL_BLUE, BLUE, BLUE, FONT_BOLD)
        ax.text(x + 0.075, y - 0.025, sub, ha="center", va="top",
                fontproperties=FONT_SMALL, color=MUTED)

    ax.text(0.5, 0.52, "问答阶段", ha="center", va="center",
            fontproperties=FONT_BOLD, color=MUTED)
    box(ax, 0.04, 0.26, 0.16, 0.16, "用户提问", FILL_GRAY, EDGE, INK, FONT_BOLD)
    box(ax, 0.29, 0.26, 0.20, 0.16, "Top-3 检索\n按 kb_id 过滤", FILL_TEAL, TEAL, TEAL, FONT_BOLD)
    box(ax, 0.58, 0.26, 0.16, 0.16, "有依据？", FILL_AMBER, AMBER, AMBER, FONT_BOLD)
    box(ax, 0.80, 0.35, 0.16, 0.15, "生成回答\n返回引用", FILL_TEAL, TEAL, TEAL, FONT_BOLD)
    box(ax, 0.80, 0.08, 0.16, 0.15, "拒答\n转人工记录", "#F8EAEA", RED, RED, FONT_BOLD)

    arrow(ax, (0.19, 0.66), (0.28, 0.66))
    arrow(ax, (0.43, 0.66), (0.52, 0.66))
    arrow(ax, (0.67, 0.66), (0.76, 0.66))
    arrow(ax, (0.20, 0.34), (0.29, 0.34))
    arrow(ax, (0.49, 0.34), (0.58, 0.34))
    arrow(ax, (0.74, 0.36), (0.80, 0.42), "是")
    arrow(ax, (0.74, 0.31), (0.80, 0.16), "否", color=RED)

    ax.text(0.5, 0.89, "RAG 问答与拒答流程", ha="center", va="center",
            fontproperties=FontProperties(fname=r"C:\Windows\Fonts\msyhbd.ttc", size=16),
            color=INK)
    fig.savefig(ASSETS / "rag-flow.png", bbox_inches="tight", facecolor="white")
    plt.close(fig)


if __name__ == "__main__":
    architecture()
    state_machine()
    rag_flow()
    print("figures generated:", ", ".join(p.name for p in ASSETS.glob("*.png")))
