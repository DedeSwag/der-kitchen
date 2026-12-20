# 食谱图片生成记录

使用内置 ImageGen 生成 41 组家庭菜肴示意图。每次将下面的通用提示词和一组菜品说明以空格连接，关闭透明背景。每组按从左到右、从上到下的顺序拆分，去除接缝，另存为 `images/cn-NNN.jpg`。编号对应 `catalog.json` 中的 `key`，与数据库自增 ID 无关。实际尺寸以文件为准，未放大插值。图片说明保留生成时的原文，校订后的菜名、用料和步骤以食谱为准。详情页显示 AI 生成标识，换成自家实拍图后标识会随文件更新。

## 通用提示词

Use case: photorealistic-natural. Asset type: one square Chinese cookbook photo atlas, highest resolution possible 3072x3072, EXACTLY 3 columns x 3 rows of nine equal square edge-to-edge food photographs in a precise contact sheet. Strictly no gutters or lines, no lettering, no writing or watermarks. Nine tightly cropped individual editorial food photos, straight grid joins at 1/3 and 2/3, each tile independent with its own bowl centered on a natural wood or stone table. Picture a warmly lit Fujian family kitchen, soft daylight from the left, subtle shadows, real food textures and vivid appetizing natural colors, 50mm shot from 55 degrees above. Use ceramic plates or bowls that suit the dish. Each finished dish fills most of its frame, food fully inside each tile, no people, utensils or extra dishes. Follow the specified order from left to right and top to bottom. No titles or labels anywhere.

## cn-001 至 cn-009

```text
Row 1: 长汀白斩河田鸡 poached chopped bone-in yellow-skinned chicken arranged on a white plate with shredded fresh ginger scallions | 客家酿豆腐 pan-seared golden rectangular tofu stuffed with minced pork in brown gravy | 梅菜扣肉 overlapping thick slices of rich shiny dark braised pork belly on a bed of chopped dark preserved mustard greens.
Row 2: 客家黄酒鸡 chopped chicken with ginger in a light golden-brown rice wine broth earthen pot | 长汀豆腐干炒肉 thin strips of brown pressed tofu stir fried with strips of lean pork and green garlic shoots | 闽西芋子包 small plump round steamed light gray taro dumplings one split open revealing pork and diced bamboo shoots on a bamboo steamer.
Row 3: 客家咸香焖鸭 soy braised duck chunks in dark caramel sauce in clay pot | 上杭萝卜干炒蛋 small golden irregular scrambled egg pieces with diced dried radish | 客家汆猪肉汤 a bowl of clear broth with tender pale slices of pork white pepper and a few spring onion rings.
```

## cn-010 至 cn-018

```text
Row 1: 河田焖鱼 braised bone-in fish steaks with ginger red chili and garlic leaves | 永定菜干炖排骨 dark greens and meaty pork rib soup | 连城白鹜鸭汤 duck soup with a few red dates and ginger.
Row 2: 长汀煎薯饼 crisp shallow-fried small flat sweet potato patties with scallions | 客家猪肉兜汤 thick clear broth with velvety irregular lean pork pieces and scallions | 闽西笋干烧五花 braised dried bamboo shoots with pork belly cubes.
Row 3: 武平猪胆干拌蒜苗 thin dark cured pork liver slices tossed with bright green garlic shoots | 长汀簸箕粄 white steamed rice rolls stuffed with diced beans and pork under fried shallots | 客家炒米粉 thin stir fried rice vermicelli with shredded cabbage pork and mushrooms.
```

## cn-019 至 cn-027

```text
Row 1: 连城涮九门头 cooked assorted cuts of sliced beef and tripe, celery in steaming clear beef broth | 永定牛肉丸汤 pale light brown round beef meatballs in clear soup and celery | 客家炸肉丸 small deep fried golden pork meatballs on white porcelain.
Row 2: 客家咸菜炒大肠 sliced cooked pork intestines stir fried with mustard pickles red chili | 红菇炖鸡 pieces of chicken and deep burgundy mushrooms in reddish soup | 长汀豆腐圆 smooth steamed white spheres made from crushed tofu sprinkled with scallions .
Row 3: 客家焖苦瓜 stuffed bitter melon rings braised with minced pork inside | 闽西糯米饭 savory dark soy sticky rice with diced mushrooms pork and peanuts | 客家艾粄 jade green mugwort rice cakes with pressed floral pattern on banana leaves.
```

## cn-028 至 cn-036

```text
Row 1: 宁化烧卖 thin ruffled wrapper shumai with taro and pork in steamer | 宁化擂茶 pale greenish tan grain tea topped with puffed rice sesame and crushed peanuts | 宁化米包子 white translucent pleated rice dumplings with a little diced bamboo shoot and pork filling visible.
Row 2: 明溪肉脯干炒芹菜 thin mahogany jerky strips with bright celery | 清流豆腐皮焖肉 wide golden tofu skin folded and braised with pork | 客家芋子牛肉羹 thick soup with small chunks of white taro and beef strips .
Row 3: 客家米酒炒蛋 irregular yellow scrambled eggs in amber rice wine broth | 客家咸肉蒸芋头 alternating thick slices of taro and streaky cured pork | 客家三及第汤 clear soup with slices of lean pork liver intestines and fresh goji leaves.
```

## cn-037 至 cn-045

```text
Row 1: 梅州盐焗鸡 salt baked golden chicken shredded into chunks, skin on | 客家酿茄子 eggplant sandwiches browned with minced pork filling | 客家酿辣椒 seared fresh green pepper halves with ground meat .
Row 2: 梅州腌面 thin yellow dry noodles with golden fried garlic scallions and minced pork | 客家猪肚鸡 peppery white broth with tripe strips and chicken pieces | 客家小炒 thin strips of dried squid pork belly tofu celery and red chili.
Row 3: 客家算盘子 thick dimpled round taro gnocchi stir fried with dried shrimp mushrooms minced pork | 客家咸菜焖猪肉 sliced marbled pork belly with plenty of braised light yellow green pickled mustard | 客家娘酒蒸鸡蛋 pale golden smooth steamed egg custard with amber wine drizzle.
```

## cn-046 至 cn-054

```text
Row 1: 赣南小炒鱼 crisp fried chunks of fish tossed in tangy dark sauce with red green peppers | 黄元米果炒腊肉 oblong yellow rice cake slices with dark cured pork and green garlic | 兴国粉笼床 bamboo steamer of fish fillets with spiced rice meal coating.
Row 2: 赣南酿油豆腐 golden fried bean curd puffs stuffed with pork | 赣南鱼饼汤 sliced oval yellow fried fish cakes in clear soup | 宁都三杯鸡 sticky soy chicken chunks ginger garlic in claypot.
Row 3: 瑞金牛肉汤 clear thick soup with tender beef pieces and ginger and spring onion | 赣南荷包胙 sticky rice and spiced fatty pork on an opened lotus leaf | 信丰萝卜饺 translucent crescent tapioca dumplings with diced radish and pork.
```

## cn-055 至 cn-063

```text
Row 1: 福州荔枝肉 crisscross cut curls of battered pork with red sweet sour glaze and water chestnuts | 佛跳墙 Fujian family chicken abalone scallop mushroom and quail egg slow stew in golden broth brown clay jar | 福州肉燕 tiny flower shaped wrinkly pale wontons floating in clear broth with green onions.
Row 2: 红糟鸡 red rice lees red chicken chunks with ginger | 南煎肝 stir fried thin pork liver with green onions and delicate glossy sauce | 福州鱼丸 large round snow white fish balls in broth one cut open with meat stuffing.
Row 3: 福州醉排骨 deep fried pork short ribs and potato chunks dark sweet sour glaze | 鸡汤汆海蚌 slices of ivory sea clam in golden chicken consommé | 福州芋泥 smooth pale mauve taro paste in a small porcelain bowl with a few red dates.
```

## cn-064 至 cn-072

```text
Row 1: 福州锅边糊 thin white rice sheets in savory soup with baby clams scallions and dried shrimp | 鸡汤线面 very thin long white noodles in chicken broth with a chicken drumstick and a boiled egg | 淡糟香螺片 light pink sliced conch stir fried with garlic leaves bamboo shoots and red rice lees.
Row 2: 爆炒双脆 stir fried scored white squid curls and thin light brown kidney pieces bamboo shoots and peppers | 福清光饼 round golden small baked sesame buns with small center holes | 福州春卷 small crispy deep fried spring rolls one split showing cabbage and pork filling.
Row 3: 红糟鳗鱼 red yeast rice fried eel steaks in chunks | 闽式芋头糕 rectangular pan fried savory taro cakes speckled with diced taro and dried shrimp | 福州蛎饼 golden fried round thick oyster fritters with peanuts and a bite revealing oysters cabbage and pork.
```

## cn-073 至 cn-081

```text
Row 1: 闽南姜母鸭 braised whole chopped duck deep chestnut glazed in plenty of thin golden ginger slices, clay pot | 厦门沙茶面 yellow noodles with tofu puffs prawns squid bean sprouts in deep orange peanut broth | 泉州海蛎煎 messy thin golden omelette with small oysters and bright chopped green garlic and sweet chili sauce.
Row 2: 同安封肉 one large square braised pork belly chunk topped with mushrooms on a crinkled cloth of tofu skin | 闽南醋肉 small bite size strips of crispy golden fried battered pork | 泉州面线糊 soupy fine vermicelli in thick pale broth with fried dough pieces sliced braised intestines scallion .
Row 3: 厦门花生汤 soft peanuts in creamy off-white sweet soup | 闽南五香卷 sliced diagonal dark golden fried tofu skin rolls with coarsely minced pork and water chestnuts | 闽南咸饭 savory rice with cabbage pork belly dried shrimp mushrooms and fried shallots.
```

## cn-082 至 cn-090

```text
Row 1: 漳州卤面 yellow noodles in thick brown gravy with pork shreds egg ribbons shiitake and shrimp | 漳州四果汤 shaved ice with colorful fruit chunks red beans tapioca pearls and lotus seed | 泉州萝卜饭 rice with white radish cubes mushrooms pork dried shrimp and chives.
Row 2: 厦门薄饼 soft white popiah rolls halved and stuffed with finely shredded cabbage carrot and pork | 沙茶牛肉 stir fried sliced beef glazed with satay and green vegetables | 闽南炸枣 several smooth round fried glutinous rice balls one cut open revealing sweet peanut filling.
Row 3: 安溪茶油鸡 pale poached chicken pieces with golden camellia oil and thin ginger | 泉州牛肉羹 thick soup with tender brown beef morsels ginger cilantro | 漳州猫仔粥 rice porridge with shrimp squid slices and greens.
```

## cn-091 至 cn-099

```text
Row 1: 莆田卤面 plump hand made noodles with oysters prawns clams leafy greens mushroom in pale thick cloudy broth | 兴化炒米粉 very fine white stir fried rice vermicelli with dried shrimp shiitake pork and chives | 莆田炝肉汤 loose shaggy pale pork slices and tofu in broth with green onions and greens.
Row 2: 莆田焖豆腐 crumbled white braised tofu with mushroom bits peanuts minced pork and scallions | 莆田红团 bright red pressed round glutinous rice cakes embossed floral surface on green leaves | 宁德黄鱼煮年糕 pan fried yellow croaker with white sliced rice cakes in creamy broth and chives.
Row 3: 福安拌面 round white noodles with brown soy garlic dressing, peanuts, chopped spring onions | 霞浦海带结炖排骨 soup of pork ribs and dark green knot kelp | 福鼎肉片 clear hot sour soup with elongated irregular stick shaped pale pink cooked pork paste dumplings cilantro and chili.
```

## cn-100 至 cn-108

```text
Row 1: 武夷熏鹅 thin sliced cooked smoked goose rich orange skin, drizzled red chili oil | 建瓯笋炒肉 pale bamboo shoots thinly sliced stir fried with slices of pork and red peppers | 建瓯光饼夹肉 flat crisp toasted bun stuffed with braised pork and mustard pickles.
Row 2: 闽北板栗烧鸡 rich dark soy chicken chunks simmered with yellow chestnuts | 沙县拌面 wide flat yellow noodles tossed in peanut butter sauce with chives | 沙县扁肉 small very thin silky wontons with a little lean meat filling floating in clear broth with chopped scallions.
Row 3: 沙县蒸饺 crescent Chinese steamed dumplings in a bamboo steamer | 沙县花生炖猪脚 small crock of trotter soup with peanuts | 建宁莲子银耳羹 soft white snow fungus dessert soup with ivory lotus seeds and a few goji berries.
```

## cn-109 至 cn-117

```text
Row 1: 番茄炒蛋 juicy red tomato wedges with tender yellow scrambled eggs | 酸辣土豆丝 very thin crisp julienne stir fried potatoes with dried red chili and green pepper shreds | 蒜蓉油麦菜 long leafy bright green stir fried Chinese lettuce with minced garlic.
Row 2: 肉末茄子 braised long purple eggplant chunks with pork mince and spring onions | 青椒肉丝 stir fried julienned green peppers and thin strips of pork | 家常烧豆腐 golden triangles of braised tofu, carrot slices green pepper and black fungus .
Row 3: 土豆炖牛腩 stew of beef brisket chunks and yellow potatoes in rich brown gravy | 香菇滑鸡 steamed chopped chicken pieces with dark shiitake mushrooms | 清蒸鲈鱼 whole steamed silver perch on oval plate soy sauce with fine scallion ginger threads.
```

## cn-118 至 cn-126

```text
Row 1: 蒜蓉西兰花 glossy green steamed broccoli with minced garlic | 蚝油生菜 neatly arranged poached green lettuce with oyster sauce | 香菇油菜 whole glazed shiitake caps with bright green baby bok choy.
Row 2: 手撕包菜 torn pale green cabbage stir fried with dried red chilies | 干锅花菜 cauliflower florets thin pork belly pieces red and green chili in iron pan | 炝炒莲藕 thin crisp lotus root rounds with dried chilies.
Row 3: 醋溜白菜 stir fried napa cabbage stems in vinegar glaze | 虾皮冬瓜 translucent green winter melon slices with tiny dried shrimps | 素炒三丝 julienned carrot green pepper and light beige bean curd sheets.
```

## cn-127 至 cn-135

```text
Row 1: 韭菜炒鸡蛋 Chinese chives chopped and scrambled with eggs | 虾仁蒸水蛋 perfectly smooth yellow steamed egg custard with plump pink shrimp on top | 苦瓜炒蛋 thin bright green ridged bitter melon crescents and yellow scrambled egg.
Row 2: 肉末蒸蛋 silky steamed egg with browned minced pork topping | 凉拌皮蛋豆腐 white silken tofu and century egg wedges in soy sauce chopped chilies chives | 白菜炖豆腐 napa cabbage soft tofu squares stewed in light broth.
Row 3: 番茄金针菇豆腐煲 red tomato soup with white tofu cubes and enoki in clay pot | 香煎脆皮豆腐 crispy golden rectangular fried tofu with scallion chili soy glaze | 青蒜炒千张 pale tofu sheet ribbons with green garlic shoots.
```

## cn-136 至 cn-144

```text
Row 1: 家常红烧肉 richly glazed caramelized pork belly cubes | 糖醋里脊 crispy long pork fingers coated in scarlet sweet sour glaze sesame seeds | 蒜薹炒肉 green garlic scape batons with thin strips of pork.
Row 2: 玉米山药炒肉 small chunks of white yam yellow corn and sliced pork | 芋头蒸排骨 short steamed pork ribs atop taro chunks | 洋葱炒牛肉 stir fried dark beef slices and red onion wedges.
Row 3: 芹菜炒香干 celery and brown pressed tofu batons | 土豆片炒肉 thin potato rounds and slices of pork stir fried with green peppers | 萝卜烧牛腩 translucent daikon wedges with slow braised beef.
```

## cn-145 至 cn-153

```text
Row 1: 可乐鸡翅 glossy caramel glazed whole chicken wing midsections | 黄焖鸡 clay pot chicken with shiitake and green bell peppers potatoes in brown gravy | 葱油鸡 scallion oil chicken chopped bone-in with copious chopped spring onions.
Row 2: 照烧鸡腿 sliced boneless glazed seared chicken thigh with sesame seeds | 青椒炒鸡胗 thin sliced chicken gizzards with green pepper chunks | 啤酒鸭 rustic brown beer braised duck with red and green pepper.
Row 3: 蒜香鸡翅 crispy pan fried chicken wing sections covered in golden fried garlic | 菠萝鸡丁 chicken breast cubes with pineapple chunks red bell pepper | 香菇蒸肉饼 round flat steamed pork patty with sliced shiitake on top.
```

## cn-154 至 cn-162

```text
Row 1: 油焖大虾 orange whole prawns glossy red sauce and ginger | 丝瓜炒虾仁 green loofah chunks stir fried with peeled shrimp | 蒜蓉粉丝蒸扇贝 scallops in shells on glass noodles with golden garlic.
Row 2: 红烧带鱼 flat silver ribbonfish sections in red soy glaze | 香煎小黄鱼 three small whole fried yellow croakers with crisp skin | 番茄鱼片 tender boneless white fish slices simmered in red tomato soup.
Row 3: 葱姜炒花蛤 stir fried clams in the shell with spring onions ginger | 韭菜炒鱿鱼 cut white squid strips stir fried with dark green chive batons | 肉末蒸鲫鱼 whole crucian carp covered in minced pork and ginger scallion.
```

## cn-163 至 cn-171

```text
Row 1: 紫菜蛋花汤 dark seaweed and yellow egg drop soup | 冬瓜排骨汤 pale translucent winter melon chunks with tender pork ribs in clear soup | 莲藕花生汤 slices of lotus root and pink peanuts in light pink broth.
Row 2: 番茄豆腐蛋花汤 tomato egg drop soup with cubes of tofu | 玉米胡萝卜排骨汤 corn cob pieces carrots and ribs | 鲫鱼豆腐汤 whole crucian fish with soft tofu in milky fish broth.
Row 3: 菠菜猪肝汤 dark green spinach with thin cooked liver slices in clear soup | 冬瓜肉丸汤 homemade pale pork meatballs with translucent winter melon | 菌菇鸡汤 assorted straw and shiitake mushrooms in clear chicken broth.
```

## cn-172 至 cn-180

```text
Row 1: 拍黄瓜 smashed dark green cucumber chunks with garlic chili oil dressing | 凉拌木耳 glossy black wood ear with slivers red onion cilantro red chili | 麻酱菠菜 dark green spinach bundles drizzled sesame paste and sesame seeds.
Row 2: 凉拌豆腐丝 off-white shredded tofu sheets with cucumber and carrot | 蒜泥白肉薄片 paper thin pale pork belly slices drizzled with garlic chili sauce | 凉拌藕片 white lotus root slices with scallions vinegar and chili.
Row 3: 白灼秋葵 aligned bright green okra with garlic soy sauce | 老醋花生 glossy dark red peanuts with cucumber and red onion in vinegar | 凉拌海带丝 narrow long dark green kelp shreds in garlic chili dressing.
```

## cn-181 至 cn-189

```text
Row 1: 葱花蛋炒饭 fluffy rice with golden egg flakes scallion | 西红柿鸡蛋面 wheat noodles in bright tomato scrambled egg broth | 肉末豆角焖面 thin wheat noodles with minced meat and cut green beans.
Row 2: 香菇鸡肉粥 creamy white rice porridge with shredded chicken and shiitake | 南瓜小米粥 yellow millet porridge with orange pumpkin cubes | 韭菜鸡蛋饼 sliced thin green chive and egg pancake wedges.
Row 3: 香葱花卷 white steamed twisted buns streaked with scallions | 白菜猪肉水饺 plump crescent boiled dumplings one opened to show pork cabbage filling | 鲜肉小馄饨 tender thin white wontons in clear broth with strips of yellow egg and seaweed.
```

## cn-190 至 cn-198

```text
Row 1: 麻婆豆腐 small soft white tofu cubes with ground beef in fragrant red chili sauce with green garlic and peppercorn powder | 回锅肉 thin curved twice cooked pork belly slices stir fried with green garlic leaves and chili bean sauce | 宫保鸡丁 diced chicken with toasted peanuts dried red chilies sections of scallion.
Row 2: 鱼香肉丝 thin stir fried shreds of pork with bamboo strips black fungus and pickled red chilies | 水煮牛肉 tender thin beef slices in deep red spicy broth garnished with dried chili and green onion | 四川干煸四季豆 deep green wrinkled cooked green beans with preserved mustard greens and minced pork .
Row 3: 川味酸菜鱼 white fish slices in pale golden broth with pickled mustard greens sour green chiles | 辣子鸡 small dry crispy fried chicken nuggets in a heap of dried chilies and sesame | 麻辣香锅 mix of prawns lotus root slices potato broccoli and tofu skin spicy dry wok.
```

## cn-199 至 cn-207

```text
Row 1: 红油口水鸡 sliced cooked chicken with skin in red chili oil crushed peanuts and sesame | 夫妻肺片 sliced beef shank and honeycomb tripe coated with bright red chili oil dressing cilantro | 川北凉粉 long white translucent rectangular mung bean jelly strips covered in red chili oil sauce .
Row 2: 粉蒸肉 soft pork belly slices coated entirely in seasoned coarse ground rice in bamboo steamer | 甜烧白 sweet steamed slices of pork belly with a thin red bean paste center over sticky rice | 四川樟茶鸭 tea smoked duck chopped into pieces with dark golden skin, small white flower buns.
Row 3: 家常鱼香茄子 long deep purple eggplant pieces with spicy garlic reddish glaze and green onion | 蚂蚁上树 thin glass noodles with minced pork and spring onions | 虎皮青椒 wrinkled seared long green peppers glazed in vinegar garlic brown sauce.
```

## cn-208 至 cn-216

```text
Row 1: 担担面 thin noodles with ground pork red chili oil and crushed peanuts in a blue porcelain bowl | 红油抄手 wrinkled wontons in glossy red oil and chopped green scallion | 四川甜水面 thick hand pulled white noodles in dark sweet soy sauce sesame paste red chili oil.
Row 2: 乐山钵钵鸡 cooked sliced chicken lotus root and potato on bamboo skewers in a red chili broth with sesame | 毛血旺 dark crimson duck blood rectangles, tripe, luncheon meat and bean sprouts in spicy red broth | 豆花鱼 tender fish slices with soft white tofu curds in red chili broth .
Row 3: 四川泡椒鸡杂 cooked chicken liver and gizzards stir fried with pickled chilies celery and ginger | 干煸牛肉丝 dark thin crispy beef shreds with bright orange carrot and celery slivers | 番茄煎蛋汤 golden fried egg sheets and tomatoes in clear soup with green onions.
```

## cn-217 至 cn-225

```text
Row 1: 粤式叉烧 red brown honey roasted pork slices | 广式烧鸭 honey crisp mahogany skin roast duck chopped on oval plate | 广式豉油鸡 golden brown soy chicken cut into even slices in soy sauce .
Row 2: 豉汁蒸排骨 small pale steamed pork ribs with fermented black beans and red chili rings | 白灼菜心 whole stalks of flowering Chinese choy sum in soy sauce | 蚝油牛肉 stir-fried silky beef slices on green vegetables.
Row 3: 咕咾肉 golden red sweet sour fried pork with pineapple bell peppers | 姜葱焗蟹 orange crab pieces ginger and green onions | 豉汁蒸鳊鱼 whole silver flat bream with black beans sliced red pepper and spring onion .
```

## cn-226 至 cn-234

```text
Row 1: 干炒牛河 broad flat rice noodles with slices of beef bean sprouts and chives | 腊味煲仔饭 claypot rice topped with sliced red Chinese sausages cured pork and bok choy | 广式肠粉 translucent white steamed rice rolls with pink shrimp inside soy sauce.
Row 2: 虾饺 plump translucent shrimp dumplings pleated in a bamboo steamer | 叉烧包 steamed fluffy white buns broken top with dark red saucy pork filling | 广式萝卜糕 pan seared square white turnip cake slices with tiny dried shrimp bits.
Row 3: 皮蛋瘦肉粥 white congee chunks of century eggs and lean pork strips | 广东生滚鱼片粥 congee with white fish slices ginger and scallion | 云吞面 thin yellow noodles in clear soup with plump shrimp wontons and choy sum.
```

## cn-235 至 cn-243

```text
Row 1: 广式老火汤 carrot green radish pork bone and dates soup in white bowl | 冬瓜薏米老鸭汤 pale broth of winter melon barley grains duck pieces ginger | 西洋菜陈肾汤 dark watercress soup with dried duck gizzard slices and pork .
Row 2: 顺德双皮奶 white velvety double skin milk pudding in porcelain bowl | 姜撞奶 plain ivory ginger milk curd in a small bowl on wooden table with fresh ginger root beside | 广式糖水红豆沙 thick red bean dessert soup with a thin strip dried tangerine peel.
Row 3: 潮州蒸鱼 steamed small silver pomfret with chopped tomatoes salted mustard greens and shiitake slivers | 潮汕蚝烙 golden crispy thin broken up oyster pancake cilantro | 潮汕砂锅虾粥 claypot rice porridge with orange whole prawns and celery.
```

## cn-244 至 cn-252

```text
Row 1: 锅包肉 large flat golden crispy fried pork pieces with thin carrot ginger and cilantro shreds in glossy light sweet vinegar glaze | 地三鲜 golden fried potato chunks purple eggplant and bell peppers in brown soy sauce | 小鸡炖蘑菇 braised rustic chicken with dark honey mushrooms and glass noodles.
Row 2: 猪肉炖粉条 large pork belly cubes stewed in brown broth with thick translucent potato noodles | 酸菜白肉 northern pickled napa cabbage and thin pale pork belly slices in clear soup | 鲶鱼炖茄子 chunks of catfish stewed with dark eggplant cilantro .
Row 3: 东北乱炖 rustic stew with corn cob pumpkin potato tomato broad green beans and pork | 东北大拉皮 broad clear starch noodles with shredded cucumber carrot egg ribbons pork and sesame dressing | 东北溜肉段 crispy pork chunks and green bell pepper in light thick glossy sauce .
```

## cn-253 至 cn-261

```text
Row 1: 排骨炖豆角 pig ribs and green broad beans stewed with potatoes | 尖椒干豆腐 flat yellow tofu sheet diamonds and long green chili pepper slices | 东北酱茄子 long purple eggplants braised intact with thick dark miso bean sauce scallions.
Row 2: 东北饭包 open green lettuce leaves filled with mashed potato rice scallions and egg soybean sauce | 酸菜猪肉饺子 white crescent boiled dumplings with chopped pickled napa and pork filling visible | 韭菜盒子 golden pan fried half moon hand pies cut open to show chives egg inside .
Row 3: 拔丝地瓜 chunks of fried orange sweet potato with fine spun caramel strings | 东北粘豆包 yellow sticky millet buns one split to reveal chunky red bean filling | 东北土豆丝饼 crisp thin round golden shredded potato pancakes.
```

## cn-262 至 cn-270

```text
Row 1: 剁椒鱼头 halved steamed large fish head blanketed with bright red chopped chilies and green onion garnish | 辣椒炒肉 thin seared pork slices with an abundance of long thin green wrinkled peppers | 小炒黄牛肉 finely sliced beef with cilantro sprigs red and green chili slices.
Row 2: 农家一碗香 fried golden egg chunks pork belly slices green and red peppers stir fried | 湖南腊味合蒸 rows of steamed smoked pork slices salted fish and cured chicken with dried red chili black beans | 湘西外婆菜 finely chopped preserved vegetables with pork mince and chopped chilies.
Row 3: 酸豆角炒肉末 finely diced pickled long beans with minced pork and chili rings | 湘味手撕鸭 shredded cooked smoked duck with strips red chilies ginger and celery | 东安子鸡 pale cooked bone in chicken strips with shredded ginger fresh red pepper vinegar sauce.
```

## cn-271 至 cn-279

```text
Row 1: 湘味攸县香干 thick slices of firm smoked tofu with garlic shoots, red pepper rings and pork in iron pot | 擂辣椒皮蛋 smashed charred green chilies with black century egg wedges in a stone mortar | 衡阳小炒脆肚 cooked pork tripe slivers with chopped chilies celery .
Row 2: 长沙米粉 bowl wide white rice noodles in broth with braised pork shreds and green onions | 湖南糖油粑粑 round flat sticky rice cakes shiny brown sugar glaze | 湘西土匪猪肝 thin seared liver slices red chili garlic greens.
Row 3: 剁椒蒸芋头 small white baby taro pieces under bright red chopped chili | 干锅茶树菇 stir fried slender brown tea tree mushrooms with some pork belly strips and chilies in iron pot | 湘式香辣虾 whole red prawns with potato batons and dried red chili.
```

## cn-280 至 cn-288

```text
Row 1: 葱烧海参 rich dark glazed sea cucumber pieces and browned scallion segments | 糖醋鲤鱼 whole curved crisp fried carp with red amber sweet and sour glaze | 九转大肠 glossy dark caramelized pork intestine cylinders topped cilantro.
Row 2: 油爆双脆 thin slices of pale pig stomach and cross cut chicken gizzards in light sauce | 山东酱爆鸡丁 small diced chicken glazed in dark sweet bean sauce with cucumber cubes | 木须肉 pork slices with scrambled eggs cucumber slices black wood ear and daylily.
Row 3: 奶汤蒲菜 pale white milky clear soup with tender ivory cattail stem segments and thin pink ham | 鲅鱼水饺 plump boiled fish dumplings, one open shows white fish and dark chives | 山东煎饼卷大葱 thin brown grain pancakes rolled around white green onion and dark bean paste.
```

## cn-289 至 cn-297

```text
Row 1: 清炖狮子头 one giant round tender pale pork meatball with wilted napa cabbage in clear soup | 松鼠鳜鱼 whole crispy crosscut mandarin fish sculptural spiky squirrel-shaped with red orange sweet sour sauce | 大煮干丝 very fine julienned tofu in clear chicken broth with ham shrimp green vegetables.
Row 2: 南京盐水鸭 sliced pale white salt poached duck | 扬州炒饭 golden egg rice grains with pink shrimps diced ham green peas | 无锡酱排骨 meaty red brown glazed short ribs.
Row 3: 响油鳝糊 thin eel shreds braised in dark soy sauce with minced garlic chives and white pepper | 桂花糖藕 round stacked lotus slices stuffed with sticky rice and honey osmanthus glaze | 鸭血粉丝汤 glass noodles in clear broth with cubes of cooked dark duck blood tofu puffs cilantro.
```

## cn-298 至 cn-306

```text
Row 1: 东坡肉 one very thick square block of red braised pork belly in individual brown ceramic pot | 龙井虾仁 small white jade shrimp with sparse green tea leaves | 西湖醋鱼 whole fish butterflied with glossy dark brown vinegar sauce.
Row 2: 油焖春笋 light brown braised spring bamboo wedges | 片儿川 noodle soup with julienned bamboo tender pork and pickled greens | 宋嫂鱼羹 amber thick fish soup with thin egg strands mushroom shredded bamboo and white fish flakes.
Row 3: 绍兴梅干菜焖肉 dark cubed pork belly braised with abundant black preserved mustard greens | 宁波雪菜大黄鱼 whole yellow croaker cooked in broth with chopped green pickles | 宁波汤圆 white glutinous rice balls in clear sweet broth one open with liquid black sesame filling.
```

## cn-307 至 cn-315

```text
Row 1: 徽州臭鳜鱼 whole braised mandarin fish in rich red brown sauce with chopped red chiles and pork bits | 徽州毛豆腐 golden pan fried rectangular fermented tofu with chili sauce | 徽州一品锅 layered hot pot with cabbage daikon meatballs pork belly slices and chicken.
Row 2: 问政山笋 stewed small bamboo shoot tips with pink Chinese ham | 黄山双菇 stir-fried brown shiitake mushrooms and ivory oyster mushrooms with scallion | 黄山烧饼 small crisp golden round flaky buns one split revealing dark preserved vegetables pork filling.
Row 3: 刀板香 steamed layered slices of cured pork belly on a wooden board | 绩溪炒粉丝 transparent fine glass noodles with shredded pork and mushrooms | 祁门中和汤 small diced white tofu soup with minced pork mushroom green onion .
```

## cn-316 至 cn-324

```text
Row 1: 余干辣椒炒肉 stir fried pale green narrow pointed peppers with slices of pork | 莲花血鸭 very dark sticky diced duck with red chili peppers | 萍乡小炒肉 thin pork slices with red chili rings, chopped green garlic and tasty brown broth.
Row 2: 南昌拌粉 spicy mixed thick rice noodles with peanuts diced radish pickles chopped scallion | 南昌瓦罐肉饼汤 clear soup with flat ground pork patty and one intact cooked egg in small brown clay pot | 景德镇冷粉 thick short white rice noodles coated with chili sauce tangerine peel and radish .
Row 3: 藜蒿炒腊肉 bright green thin artemisia sticks with smoked pork slices | 鄱阳湖胖鱼头 clear milky large fish head soup with tofu scallion | 酒糟汤圆 small white rice balls sweet fermented rice grains and egg ribbons in clear syrup.
```

## cn-325 至 cn-333

```text
Row 1: 北京烤鸭 sliced crisp roasted duck breast dark red skin with spring pancakes cucumber scallion and sweet bean sauce | 京酱肉丝 thin pork shreds dark brown bean paste with white scallion slivers, square tofu sheets | 老北京炸酱面 thick hand cut wheat noodles with dark diced pork bean sauce and shredded cucumber radish.
Row 2: 北京涮羊肉 thin fully cooked lamb slices napa tofu in traditional copper chimney hot pot | 芥末墩 neat round cylinders of blanched napa cabbage with yellow mustard | 焦溜丸子 fried pork balls with shiny brown sauce bamboo slice and wood ear .
Row 3: 老北京褡裢火烧 rectangular long golden pan fried stuffed pies | 驴打滚 sliced rolls of glutinous rice dough with spiral red bean paste dusted roasted soybean powder | 豌豆黄 neat light yellow square cakes of smooth pea puree .
```

## cn-334 至 cn-342

```text
Row 1: 陕西油泼面 very wide rippled hand pulled noodles with red chili flakes minced garlic green bok choy | 岐山臊子面 noodle soup bright red broth with tiny diced pork tofu carrot yellow egg and chives | 腊汁肉夹馍 round flat pale baked bun cut open with abundant chopped stewed pork.
Row 2: 陕西凉皮 broad white cold wheat skin noodles chili oil cucumber batons and wheat gluten cubes | 兰州牛肉面 thin pulled noodles in clear broth slices of cooked beef white radish cilantro red chili oil | 孜然羊肉 stir fried thin lamb pieces with onion and coarse cumin spices .
Row 3: 新疆大盘鸡 wide handmade noodles with stewed bone-in chicken large potato chunks red green pepper | 新疆手抓饭 yellow rice pilaf with orange carrot sticks raisins and cooked lamb chunks | 宁夏手抓羊肉 rows of plain boiled bone in lamb ribs on white plate with fresh garlic and cumin.
```

## cn-343 至 cn-351

```text
Row 1: 如意冬瓜甑 an edible deep cylinder of green-skinned winter melon with a carved scalloped rim filled with clear chicken mushroom shrimp soup in a ceramic bowl | 萝卜干蒸排骨 tender pale steamed individual pork rib chunks covered with tiny minced golden preserved radish on white plate garnished with scallion | 宁化勺子粉 very thin white rice vermicelli in clear broth with lightly coated tender pork slices crisp brown fried shallot and green spring onion.
Row 2: 长汀泡猪腰 soup of neat cross-hatched cooked light brown pork kidney blossom slices ginger matchsticks and celery in clear golden broth | 客家酿香菇 a flower of whole brown shiitake mushrooms stuffed with golden pork mince facing up drizzled with shiny soy sauce | 明笋干老鸭煲 rich light amber soup with strips of brown dried bamboo shoots bone-in duck pieces ginger scallions in earthenware casserole.
Row 3: 永定菜干焖饭 deep bowl of tan cooked rice mixed with chopped dark dried greens tiny pork belly cubes and fragrant shallots | 长汀腐竹炒芹菜 bright green celery batons stir fried with short golden wrinkly bean curd sticks and red chili | 连城地瓜干花生汤 peeled roasted peanuts and deep orange thin sliced dried sweet potato strips in clear amber dessert soup.
```

## cn-352 至 cn-360

```text
Row 1: 福州爆炒双脆 glossy stir fried semi-transparent ivory jellyfish skin sheets and crosshatched cooked brown pork kidney blossoms with green stems and a few red pepper pieces | 龙岩清汤粉 thin white rice noodle soup topped with slices of lean boiled pork chopped scallions crispy fried garlic and bean sprouts | 漳州手抓面 thin round disc made of fine yellow noodles folded around a block of golden fried tofu brushed with peanut and satay sauce.
Row 2: 闽南海蛎豆腐汤 a simple bowl of tender ivory tofu cubes with plump cooked oysters and green garlic leaves in light broth | 莆田煎粿 a few flat golden brown rice batter pancakes full of bright orange shredded pumpkin green chive pieces and bean sprouts | 泉州烧肉粽 triangular golden sticky brown rice dumpling on open bamboo leaf split to show braised pork and whole chestnut in center, with thick reddish dipping sauce.
Row 3: 福州葱肉饼 sesame-crusted baked round flat buns with one broken to show a center of abundant green scallions and diced pork | 黄鱼鲞蒸肉饼 shallow steamed pork mince patty with long golden dried yellow croaker fillet strips and ginger on top in ceramic dish | 厦门白灼小管 whole small tender cooked squid with violet flecked skin and curled tentacles in neat rows on white plate next to ginger soy dipping sauce.
```

## cn-361 至 cn-369

```text
Row 1: 蒜蓉空心菜 wilted water spinach with long vivid green hollow stems and minced garlic | 椒盐杏鲍菇 crisp golden dry pan fried wide strips of king oyster mushroom with black pepper ground salt and diced spring onion | 腐竹烧木耳 saucy wrinkled beige bean curd sticks braised with black wood ear mushrooms and bright orange carrot slices.
Row 2: 清炒豌豆尖 fresh glossy cooked green pea shoots with curled tendrils and garlic slices | 彩椒炒玉米 bright yellow sweetcorn kernels stir fried with diced red green bell peppers | 雪菜毛豆 chopped olive pickled mustard greens with plump green shelled edamame beans and dried red chilli.
Row 3: 醋溜绿豆芽 glossy white mung bean sprouts with yellow tips stir fried with red chili pieces and green chives | 酸汤娃娃菜 soft yellow baby napa cabbage leaves in an orange red tomato broth with thin enoki mushrooms | 豆豉蒸南瓜 bright orange crescent slices of pumpkin arranged in a ring, topped with fermented black beans, green scallion and garlic.
```
