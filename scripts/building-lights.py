"""건물 사진(assets/buildings/*.jpg), 사옥 그림(assets/hq/*.png), 도시 전경(assets/title/city-*.jpg)마다
창문 지도(같은 폴더의 lights/*.webp)를 만든다.

사용: python scripts/building-lights.py   (numpy, opencv-python 필요)
새 그림을 넣으면 OUTLINES(사옥은 HQ_OUTLINES)에 건물 윤곽을 사진 크기의 % 좌표로 대강 적고 다시 실행한다.
지도 위 절반은 창문이 켜지는 순서(어두울수록 먼저), 아래 절반은 건물 윤곽이다.

도시 전경은 입주한 건물 수에 따라 불이 덜 켜진 그림(assets/title/evening/city-*-0~7.webp)도 만든다. 8채면 원본 사진이다.
"""
import zlib
from pathlib import Path

import cv2
import numpy as np

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/static/assets"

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
    "daejeon-4": [(20, 20), (30, 10), (68, 6), (73, 18), (73, 86), (21, 86)],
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

HQ_OUTLINES = {
    "hq-lv1": [(25, 29), (66, 7), (78, 32), (78, 84), (66, 86), (25, 84)],
    "hq-lv2": [(35, 21), (53, 7), (66, 20), (66, 82), (57, 91), (36, 87)],
    "hq-lv3": [(26, 18), (34, 6), (48, 18), (48, 38), (53, 37), (52, 27), (58, 23), (72, 22), (73, 80), (33, 86), (27, 76)],
    "hq-lv4": [(21, 65), (41, 63), (41, 22), (55, 8), (63, 13), (62, 78), (45, 86), (21, 84)],
    "hq-lv5": [(8, 67), (25, 63), (43, 60), (44, 11), (55, 8), (56, 20), (57, 58), (75, 60), (95, 72), (95, 85), (80, 88), (57, 74), (35, 76), (8, 78)],
    "branch-tokyo": [(37, 16), (46, 7), (60, 15), (64, 36), (64, 72), (65, 88), (42, 90), (35, 78), (37, 70)],
    "branch-siliconvalley": [(14, 31), (35, 28), (48, 34), (75, 36), (76, 44), (90, 62), (90, 74), (70, 76), (45, 68), (36, 70), (17, 68), (16, 45)],
    "branch-london": [(41, 22), (47, 7), (57, 12), (58, 43), (60, 50), (59, 82), (34, 84), (34, 62), (41, 58)],
    "branch-singapore": [(41, 15), (51, 5), (59, 17), (59, 68), (76, 72), (76, 83), (42, 82), (42, 62)],
}

# 하늘과 색이 비슷해 GrabCut이 놓치는 옥상 유리 구조물. 정확한 좌표를 그대로 건물에 더한다.
CROWNS = {
    "branch-tokyo": [[(37.6, 16.6), (42.3, 7), (44, 8.2), (46, 6.6), (60, 14.3), (60.8, 17), (60.8, 24), (37.6, 24)]],
    "branch-london": [[(43.1, 13.2), (47, 7.8), (50.9, 7.1), (56.7, 11.5), (57.2, 16.5), (57.2, 20), (43.1, 20)]],
    "branch-singapore": [[(46.4, 10.6), (51.8, 5.2), (55.4, 11.7), (55.4, 20), (46.4, 20)],
                         [(41.6, 15.1), (44.7, 13), (46.4, 14.4), (46.4, 22), (41.6, 22)],
                         [(55.4, 15.4), (58.8, 18.8), (58.8, 26), (55.4, 26)]],
}

# 이야기 그림: 이 자리의 창문만 켜진다.
STORY_WINDOWS = {
    "yeouido-rumor": [(44.4, 9.4), (48.4, 5), (52.4, 5), (55.6, 9.4), (55.6, 16.8), (50, 14), (44.4, 16.8)],
}

# 도시 전경: 불이 처음 켜지는 곳, 그리고 건물에 가려 위쪽 하늘과 이어지지 않는 하늘의 한 점들(% 좌표).
CITIES = {
    "city-cheongju": ((66, 50), []),
    "city-sejong": ((70, 52), []),
    "city-daejeon": ((70, 55), [(49.7, 39.8), (56.6, 39), (60, 40.1), (65.8, 41.9), (70.6, 41.9), (76.9, 41.9), (85.5, 44), (91.5, 41), (95.5, 44.3)]),
    "city-busan": ((84, 62), []),
    "city-incheon": ((30, 60), [(94, 38), (69.3, 45.4), (73.9, 44), (95.7, 46.8)]),
    "city-seoul": ((36, 55), []),
}

# 도시 불빛이 아니라 노을이 비쳐 밝은 물. 불을 꺼도 그대로 둔다.
SUNSET_WATER = {
    "city-seoul": [(57, 45.5), (61, 45.5), (70, 47.8), (75.3, 50), (74.5, 52.3), (69.5, 56), (68, 60), (68.2, 63), (52, 63),
                   (44.5, 62), (44.5, 56.5), (49, 53.2), (57, 50.8), (58.3, 50), (57.5, 47.8)],
}

# 입주 0~7채일 때 켜지는 정도. city-lights.js의 LEVELS와 같아야 한다.
EVENINGS = [.05, .155, .26, .365, .47, .575, .68, .785]


def polygon(points):
    return np.array([[x * 6.88, y * 3.84] for x, y in points], np.int32)


def ellipse(radius):
    return cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * radius + 1, 2 * radius + 1))


def outline(photo, points, crowns=()):
    """대강 그린 윤곽을 GrabCut으로 실제 건물 가장자리에 맞춘다."""
    height, width = photo.shape[:2]
    small = cv2.resize(photo, (688, 384))
    rough = np.zeros((384, 688), np.uint8)
    cv2.fillPoly(rough, [polygon(points)], 255)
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
    for crown in crowns:
        cv2.fillPoly(mask, [polygon(crown)], 255)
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


def city_outline(photo, sky_points):
    """매끈하게 이어지는 하늘을 빼고 남은 땅, 물, 건물."""
    edges = cv2.morphologyEx(cv2.GaussianBlur(photo, (0, 0), 1), cv2.MORPH_GRADIENT, np.ones((3, 3), np.uint8)).max(2)
    smooth = (edges <= 16).astype(np.uint8)
    smooth[480:] = 0
    _, parts = cv2.connectedComponents(cv2.erode(smooth, np.ones((3, 3), np.uint8)))
    seeds = set(parts[0])
    for x, y in sky_points:
        row, column = int(y * 7.68), int(x * 13.76)
        seeds |= set(parts[row - 9:row + 10, column - 9:column + 10].ravel())
    sky = cv2.dilate(np.isin(parts, list(seeds - {0})).astype(np.uint8), np.ones((5, 5), np.uint8))
    # 건물에 붙은 납작한 구름 조각을 떼어 낸다.
    sky = 1 - cv2.morphologyEx(1 - sky, cv2.MORPH_OPEN, np.ones((45, 5), np.uint8))
    _, ground = cv2.connectedComponents(1 - sky, connectivity=4)
    return cv2.GaussianBlur((ground == ground[-1, 0]).astype(np.float32), (0, 0), 1)


def city_order(photo, city, start, seed):
    """창문마다 0(먼저)~1(나중). 도심에서 시작해 바깥으로 번진다."""
    image = photo.astype(np.float32) / 255
    warm = image[..., 2] - image[..., 0]
    light = image @ np.array([.11, .59, .3], np.float32)
    windows = ((warm > .1) & (light > .3) & (city > .5)).astype(np.uint8)
    count, parts, stats, _ = cv2.connectedComponentsWithStats(windows, connectivity=4)
    yy, xx = np.mgrid[0:768, 0:1376]
    away = np.hypot(xx - start[0] * 13.76, (yy - start[1] * 7.68) * .8)
    away = np.clip(away / np.percentile(away[windows > 0], 98), 0, 1)
    # 창문 하나는 한꺼번에 켜지고, 노을이 비친 유리벽이나 길처럼 큰 덩어리는 빛이 훑고 지나간다.
    sizes = np.bincount(parts.ravel())
    whole = (np.bincount(parts.ravel(), away.ravel()) / sizes)[parts]
    large = (stats[:, cv2.CC_STAT_WIDTH] > 34) | (stats[:, cv2.CC_STAT_HEIGHT] > 34)
    noise = np.where(large, .5, np.random.default_rng(seed).random(count))
    order = np.where(large[parts], away, whole) * .68 + noise[parts] * .32
    # 어느 도시든 같은 정도를 켜면 창문 넓이의 같은 비율이 켜지게 고르게 편다.
    order = np.interp(order, np.quantile(order[parts > 0], np.linspace(0, 1, 65)), np.linspace(0, 1, 65))
    _, nearest = cv2.distanceTransformWithLabels((parts == 0).astype(np.uint8), cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)
    lookup = np.zeros(nearest.max() + 1, np.float32)
    lookup[nearest[parts > 0]] = order[parts > 0]
    return lookup[nearest]


def write_maps(folder, extension, names, maps):
    (folder / "lights").mkdir(exist_ok=True)
    for name in names:
        photo = cv2.resize(cv2.imread(str(folder / f"{name}.{extension}")), (1376, 768), interpolation=cv2.INTER_AREA)
        order, building = maps(name, photo, zlib.crc32(name.encode()))
        halves = [cv2.resize(half, (1032, 576), interpolation=cv2.INTER_AREA) for half in (order, building)]
        pixels = np.dstack([np.vstack(halves) * 255] * 3).clip(0, 255).astype(np.uint8)
        cv2.imwrite(str(folder / "lights" / f"{name}.webp"), pixels, [cv2.IMWRITE_WEBP_QUALITY, 70])


def building_maps(outlines):
    def maps(name, photo, seed):
        building = outline(photo, outlines[name], CROWNS.get(name, ()))
        return lighting_order(photo, building, seed), building
    return maps


def story_maps(name, photo, seed):
    windows = cv2.resize(cv2.fillPoly(np.zeros((384, 688), np.uint8), [polygon(STORY_WINDOWS[name])], 1), (1376, 768)).astype(np.float32)
    windows = cv2.GaussianBlur(windows, (0, 0), 1.2)
    return lighting_order(photo, windows, seed), windows


def city_maps(name, photo, seed):
    start, sky_points = CITIES[name]
    city = city_outline(photo, sky_points)
    if name in SUNSET_WATER:
        water = cv2.resize(cv2.fillPoly(np.zeros((384, 688), np.uint8), [polygon(SUNSET_WATER[name])], 1), (1376, 768)).astype(np.float32)
        city = city * (1 - cv2.GaussianBlur(water, (0, 0), 5))
    return city_order(photo, city, start, seed), city


def smoothstep(start, end, value):
    x = np.clip((value - start) / (end - start), 0, 1)
    return x * x * (3 - 2 * x)


def write_evenings(folder, names):
    """deal-lights.js의 SCENE과 같은 계산으로 불이 일부만 켜진 도시를 그린다."""
    (folder / "evening").mkdir(exist_ok=True)
    for name in names:
        photo = cv2.imread(str(folder / f"{name}.jpg"))
        height, width = photo.shape[:2]
        pixels = photo.astype(np.float32) / 255
        halves = cv2.imread(str(folder / "lights" / f"{name}.webp"), 0).astype(np.float32) / 255
        order, city = (cv2.resize(half, (width, height)) for half in np.vsplit(halves, 2))
        order = order * .88
        warm = pixels[..., 2] - pixels[..., 0]
        light = pixels @ np.array([.11, .59, .3], np.float32)
        windows = np.clip(np.clip((warm - .06) / .2, 0, 1) * np.clip((light - .28) / .3, 0, 1) * 1.25, 0, 1) * city
        spread = lambda layer: cv2.GaussianBlur(layer, (0, 0), width * 6.26 / 344)
        everywhere = spread(windows)
        spill = np.clip(np.clip(everywhere * 1.6, 0, 1) * 1.1 + city * .35, 0, .92)
        spill *= 1 - .9 * (1 - city) * (1 - smoothstep(.8, .92, np.arange(height) / height))[:, None]
        dusk = pixels + (light[..., None] * np.array([.608, .464, .40]) - pixels) * spill[..., None]
        glass = np.array([.12, .075, .055]) + light[..., None] * np.array([.18, .13, .10])
        for stage, level in enumerate(EVENINGS):
            lit = smoothstep(order, order + .05, level)
            share = np.clip(spread(windows * lit) / np.maximum(everywhere, .004), 0, 1)[..., None]
            wall = dusk + (pixels - dusk) * share
            pane = glass + (pixels - glass) * lit[..., None]
            picture = wall + (pane - wall) * windows[..., None]
            cv2.imwrite(str(folder / "evening" / f"{name}-{stage}.webp"), (picture * 255).clip(0, 255).round().astype(np.uint8),
                        [cv2.IMWRITE_WEBP_QUALITY, 82])


def main():
    write_maps(ASSETS / "buildings", "jpg", OUTLINES, building_maps(OUTLINES))
    write_maps(ASSETS / "hq", "png", HQ_OUTLINES, building_maps(HQ_OUTLINES))
    write_maps(ASSETS / "events", "webp", STORY_WINDOWS, story_maps)
    write_maps(ASSETS / "title", "jpg", CITIES, city_maps)
    write_evenings(ASSETS / "title", CITIES)


if __name__ == "__main__":
    main()
