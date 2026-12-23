"""건물 사진(assets/buildings/*.jpg)마다 매매 장면용 창문 지도(assets/buildings/lights/*.webp)를 만든다.

사용: python scripts/building-lights.py   (numpy, opencv-python 필요)
새 건물 사진을 넣으면 OUTLINES에 건물 윤곽을 사진 크기의 % 좌표로 대강 적고 다시 실행한다.
지도 위 절반은 창문이 켜지는 순서(어두울수록 먼저), 아래 절반은 건물 윤곽이다.
"""
import zlib
from pathlib import Path

import cv2
import numpy as np

BUILDINGS = Path(__file__).resolve().parent.parent / "src/main/resources/static/assets/buildings"

OUTLINES = {
    "busan-1": [(23, 14), (33, 3), (56, 1), (74, 18), (75, 48), (83, 55), (82, 70), (48, 96), (38, 84), (30, 74), (23, 30)],
    "busan-2": [(23, 14), (37, 4), (76, 24), (76, 86), (24, 92)],
    "busan-3": [(42, 18), (71, 4), (82, 18), (82, 70), (76, 77), (42, 72)],
    "busan-4": [(31, 17), (43, 3), (70, 13), (69, 78), (50, 80), (31, 76)],
    "cheongju-1": [(33, 17), (54, 4), (73, 20), (73, 86), (34, 90)],
    "cheongju-2": [(27, 0), (76, 0), (76, 78), (29, 80)],
    "cheongju-3": [(26, 20), (38, 4), (75, 28), (75, 68), (56, 76), (27, 79)],
    "cheongju-4": [(39, 18), (58, 4), (70, 7), (70, 72), (39, 79)],
    "daejeon-1": [(30, 17), (41, 3), (63, 6), (80, 22), (80, 82), (52, 90), (32, 74)],
    "daejeon-2": [(22, 28), (53, 4), (75, 28), (74, 86), (50, 92), (22, 80)],
    "daejeon-3": [(28, 20), (62, 3), (72, 22), (72, 82), (29, 84)],
    "daejeon-4": [(20, 20), (30, 10), (68, 6), (79, 18), (78, 86), (21, 86)],
    "incheon-1": [(25, 20), (52, 1), (75, 22), (75, 82), (34, 90), (26, 82)],
    "incheon-2": [(5, 28), (33, 14), (83, 34), (83, 54), (36, 70), (8, 66)],
    "incheon-3": [(20, 28), (33, 5), (65, 24), (76, 55), (66, 74), (24, 86)],
    "incheon-4": [(22, 0), (74, 0), (76, 76), (22, 74)],
    "sejong-1": [(20, 20), (40, 6), (78, 20), (80, 74), (40, 88), (20, 78)],
    "sejong-2": [(29, 14), (42, 8), (62, 8), (72, 14), (72, 84), (28, 84)],
    "sejong-3": [(21, 20), (38, 4), (84, 23), (84, 80), (22, 82)],
    "sejong-4": [(30, 18), (57, 6), (76, 18), (76, 82), (38, 86), (31, 78)],
    "seoul-1": [(31, 20), (66, 4), (77, 20), (78, 88), (31, 86)],
    "seoul-2": [(25, 0), (77, 0), (78, 82), (27, 80)],
    "seoul-3": [(37, 8), (58, 2), (65, 8), (66, 86), (38, 86)],
    "seoul-4": [(41, 8), (50, 4), (58, 8), (60, 56), (74, 64), (74, 78), (50, 84), (32, 72), (33, 60), (43, 54)],
}


def ellipse(radius):
    return cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * radius + 1, 2 * radius + 1))


def outline(photo, points):
    """대강 그린 윤곽을 GrabCut으로 실제 건물 가장자리에 맞춘다."""
    height, width = photo.shape[:2]
    small = cv2.resize(photo, (688, 384))
    rough = np.zeros((384, 688), np.uint8)
    cv2.fillPoly(rough, [np.array([[x * 6.88, y * 3.84] for x, y in points], np.int32)], 255)
    padded = cv2.copyMakeBorder(rough, 40, 40, 0, 0, cv2.BORDER_REPLICATE)
    inside = cv2.erode(padded, ellipse(26))[40:-40]
    labels = np.full(rough.shape, cv2.GC_BGD, np.uint8)
    labels[cv2.dilate(rough, ellipse(12)) > 0] = cv2.GC_PR_BGD
    labels[rough > 0] = cv2.GC_PR_FGD
    labels[inside > 0] = cv2.GC_FGD
    cv2.grabCut(small, labels, None, np.zeros((1, 65)), np.zeros((1, 65)), 6, cv2.GC_INIT_WITH_MASK)
    mask = np.where((labels == cv2.GC_FGD) | (labels == cv2.GC_PR_FGD), 255, 0).astype(np.uint8)
    mask = cv2.morphologyEx(cv2.morphologyEx(mask, cv2.MORPH_OPEN, ellipse(3)), cv2.MORPH_CLOSE, ellipse(5))
    count, parts, stats, _ = cv2.connectedComponentsWithStats(mask)
    if count > 1:
        mask = np.where(parts == 1 + np.argmax(stats[1:, cv2.CC_STAT_AREA]), 255, 0).astype(np.uint8)
    cv2.drawContours(mask, cv2.findContours(mask, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)[0], -1, 255, -1)
    mask = cv2.resize(cv2.GaussianBlur(mask, (0, 0), 1.2), (width, height), interpolation=cv2.INTER_CUBIC)
    return mask.astype(np.float32) / 255


def lighting_order(photo, building, seed):
    """창문마다 0(먼저)~1(나중). 아래층부터 켜지되 창문마다 조금씩 어긋난다."""
    image = photo.astype(np.float32) / 255
    blue, green, red = image[..., 0], image[..., 1], image[..., 2]
    light = .3 * red + .59 * green + .11 * blue
    # deal-lights.js의 windowAt과 같은 식이어야 한다.
    windows = np.clip(np.clip((red - blue - .06) / .2, 0, 1) * np.clip((light - .28) / .3, 0, 1) * 1.25, 0, 1) * building
    rows = np.where(building.max(1) > .5)[0]
    top, bottom = rows[0], rows[-1]
    # 창틀로 나뉜 유리는 한 창문으로 묶고, 여러 층에 걸친 덩어리만 층과 칸으로 나눈다.
    joined = cv2.morphologyEx((windows > .35).astype(np.uint8), cv2.MORPH_CLOSE, np.ones((7, 9), np.uint8))
    count, parts, stats, _ = cv2.connectedComponentsWithStats(joined, connectivity=4)
    yy, xx = np.mgrid[0:image.shape[0], 0:image.shape[1]]
    large = np.isin(parts, [i for i in range(1, count) if stats[i, 2] > 130 or stats[i, 3] > 105])
    cell = (yy // max(40, (bottom - top) / 9)).astype(int) * 100 + xx // 64
    ids = np.where(parts > 0, parts + np.where(large, (cell + 1) * 100000, 0), 0)
    names, index, sizes = np.unique(ids, return_inverse=True, return_counts=True)
    index = index.reshape(ids.shape)
    middle = np.bincount(index.ravel(), yy.ravel()) / sizes
    order = np.clip((bottom - middle) / (bottom - top), 0, 1) * .74 + np.random.default_rng(seed).random(len(names)) * .26
    order = order[index]
    # 창문 밖은 가장 가까운 창문의 순서를 따른다.
    _, nearest = cv2.distanceTransformWithLabels((ids == 0).astype(np.uint8), cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)
    lookup = np.zeros(nearest.max() + 1, np.float32)
    lookup[nearest[ids > 0]] = order[ids > 0]
    return lookup[nearest]


def main():
    (BUILDINGS / "lights").mkdir(exist_ok=True)
    for name, points in OUTLINES.items():
        photo = cv2.imread(str(BUILDINGS / f"{name}.jpg"))
        building = outline(photo, points)
        order = lighting_order(photo, building, zlib.crc32(name.encode()))
        halves = [cv2.resize(half, (1032, 576), interpolation=cv2.INTER_AREA) for half in (order, building)]
        pixels = np.dstack([np.vstack(halves) * 255] * 3).clip(0, 255).astype(np.uint8)
        cv2.imwrite(str(BUILDINGS / "lights" / f"{name}.webp"), pixels, [cv2.IMWRITE_WEBP_QUALITY, 70])


if __name__ == "__main__":
    main()
