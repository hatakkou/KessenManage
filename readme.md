# KessenManage
Minecraft Paper 26.3　で決闘を行うプラグインです。
## 決闘の始め方

### 1. 「決闘の書」アイテムとメニューから

1. サーバーに参加すると「決闘の書」が自動で配布されます (すでに持っている場合は重複しません)。なくした場合は `/kessen item` で受け取れます。
2. 「決闘の書」を空中またはブロックに向けて**右クリック**すると、決闘メニュー (チェスト画面の GUI) が開きます。
3. 「決闘の書」を持ったまま**プレイヤーを右クリック**すると、そのプレイヤーに 1 対 1 の申請を送れます。
4. メインメニューからは次の操作ができます。
   - **1対1の決闘**: 相手を 1 人選んで「申請する」
   - **チーム戦**: 上部タブでチームを選び、プレイヤーの頭をクリックして最大 4 チームに振り分け、2 チーム以上にメンバーを入れて「チーム戦を申請する」
   - **バトルロイヤル（全員敵）**: 対戦相手を 1 人以上選んで「申請する」(自分を含めた全員が敵同士)
   - **決闘の申請一覧**: 届いた申請の承認・拒否、自分の申請の取り下げ、承認済み申請の辞退
5. 申請は**参加者全員の承認**で決闘が始まります (申請者自身も参加者なら自動承認)。承認待ちの参加者にはチャットで `[承認]` / `[拒否]` ボタン付きの通知が届き、メニューの「決闘の申請一覧」からも操作できます。
6. 申請の有効期限は既定で 60 秒です (`request.timeout-seconds`)。期限切れ、参加者の退出、別の決闘の開始、プラグインの停止などで申請は取り消されます。

### 2. コマンドから (OP 権限)

- `/kessen item <プレイヤー|セレクタ>` — 指定したプレイヤーに「決闘の書」を付与 (例: `/kessen item @p`、`/kessen item @a`、`/kessen item Steve`)。コマンドブロックやコンソールからも実行できます
- `/kessen start <プレイヤー1> <プレイヤー2> [プレイヤー3 ...]` — 指定した全員が敵同士のバトルロイヤルを即開始 (2 人なら 1 対 1)
- `/kessen team <プレイヤー...> vs <プレイヤー...> [vs ...]` — `vs` 区切りでチームを指定してチーム戦を即開始 (最大 4 チーム)
- 進行中の決闘は `/kessen stop` で中止、`/kessen win <プレイヤー>` で指定プレイヤーの勝利として終了できます

## 勝利時の演出

- 画面中央に「○○の勝利！！」のタイトルを表示します (1 対 1・バトルロイヤルでは勝者プレイヤー名、チーム戦では勝利チーム名)。
- 名前が長くタイトルが画面からはみ出す場合は、Minecraft 標準フォントの描画幅を計算して自動で表示を調整します (最小 GUI 幅 320px 基準、タイトルは 4 倍・サブタイトルは 2 倍表示)。
  - まず名前をタイトル、残りの文言をサブタイトルにして 2 行表示します (例: 「Player12345」「の勝利！！」)。
  - 名前が 4 倍表示に収まらない場合は、タイトル全体をサブタイトル枠の 2 倍表示へ自動縮小して 1 行にします (例: 「.RagedRoom051473の勝利！！」)。
  - それでも 2 倍表示に収まらない場合は、残りの文言をタイトル、名前をサブタイトルにして 2 行表示します (例: 「の勝利！！」「VeryLongPlayerName」)。サブタイトルにも収まらない名前は末尾を「…」で省略します。
  - カスタム書式でも幅に応じて 2 行へ折り返します。
- 効果音 `ui.toast.challenge_complete` (`minecraft:ui.toast.challenge_complete`) を、タイトルとともに勝利側の生存プレイヤーと同じワールドにいる半径 200 ブロック以内のプレイヤーへ再生します。
- チャットに「○○が△△に決闘に勝った！」を**全オンラインプレイヤーとコンソール**へ送信します (音声なし)。チーム戦では敗北チーム名が「、」区切りで入ります。
- 全員が脱落した場合は引き分けとして `victory.draw-format` のメッセージを全員のチャットへ送ります。
- 開始前のカウントダウン (既定 3 秒) 中は、参加者がダメージを受けたり与えたりしません。
- 脱落判定は死亡または退出です。最後に生存者が残った陣営が勝利します。
- 決闘中に死亡した場合は、既定でアイテムと経験値を保持します (`keep-inventory-on-death: false` でドロップに変更できます)。

## 報酬 (オプション)

`config.yml` の `reward.enabled: true` で有効になります (既定は `false`。サンプルとして DIAMOND×3 とエンチャント付き IRON_SWORD を定義済み)。

- `reward.recipients: ALL_WINNERS` (既定) — 勝利側のオンラインメンバー全員に付与
- `reward.recipients: SURVIVORS` — 決闘終了時に生存している勝利メンバーのみに付与
- 付与時にインベントリがいっぱいだった分は足元にドロップします
- 各アイテムは `material` / `amount` / `display-name` / `lore` / `enchantments` (エンチャント名: レベル) を設定できます

## アリーナ (オプション)

- 立ちたい場所で `/kessen arena add` を実行すると、その座標と向きが `config.yml` の `arena.spawns` に保存されます
- `/kessen arena enable` (または `config.yml` の `arena.enabled: true`) で有効化します
- 決闘開始時に、陣営ごとに `arena.spawns[陣営番号 % 登録スポーン数]` へテレポートします
- `/kessen arena list` で一覧、`/kessen arena disable` で無効化、`/kessen arena clear` で全削除

## 装備固定 (オプション)

決闘のオプションとして、決められた固定装備だけで戦う「装備固定」を利用できます。

- デフォルトの固定装備は **木の斧×1、土×64×2スタック、りんご×64** です
- 決闘開始時に参加者全員の所持品 (ホットバー・メインインベントリ・防具・オフハンド) を退避し、固定装備を付与します
- 決闘終了時 (勝利・引き分け・中止・カウントダウン中の中断・退出・プラグイン停止) に、退避した装備を元に戻します
- オフラインで終了した場合やサーバーがクラッシュした場合も、次回ログイン時に復元します
- 固定決闘中は死亡時のアイテム保持が強制され、アイテムのドロップ・拾得・他のインベントリの操作は禁止されます
- 経験値とエンダーチェストは退避対象外です

### 装備セットの編集

- `/kessen loadout` で仮想チェスト GUI が開き、固定装備を自由に出し入れできます (ブロックは設置されません)
  - 上3段: メインインベントリ / 4段目: ホットバー / 5段目: 防具4枠+オフハンド に対応します
  - 閉じると内容が `plugins/KessenManage/loadout.yml` に保存されます (空の状態では保存されません)
- `/kessen loadout reset` でデフォルトの装備に戻します

### オプションの指定

- **メニューから**: メインメニューの「装備固定: ON/OFF」を切り替えると、自分が申請する決闘が装備固定になります
- **コマンドから**: `/kessen start <プレイヤー...> -fixed` または `/kessen team <...> -fixed`
- 申請の通知・一覧・詳細画面に「装備: 固定」と表示されます

## 範囲消去 (マーカーエリア)

`config.yml` の `clear.marker-material` (既定 `GOLD_BLOCK`) のブロックを地面などに置くと、そのブロック1個1個がエリアの柱になります。

1. 消したい範囲の底面にマーカーブロックを隙間なく繋がるように並べる
2. いずれかのマーカーを視線で狙って `/kessen clear register <エリア名>` を実行 (最大 100 ブロック先、最大 4096 マーカー)
   - 繋がっているマーカーブロックがまとめて1エリアとして登録され、`plugins/KessenManage/clear-areas.yml` に保存されます
3. `/kessen clear <エリア名>` で、各マーカーの位置からワールド最大高さまでを空気に置き換えます
   - マーカー自身も空気になります (エリア情報はファイルに残るので繰り返し実行できます)
   - 処理は `clear.blocks-per-tick` 個ずつティック分割され、実行者に進捗が表示されます
4. 残したいブロックは `/kessen clear exception` で例外指定モードに入り、**右クリックで追加・左クリックで解除**します
   - クリックしたブロックが登録済みエリアの対象範囲に属している場合、そのエリアの例外として保存されます
   - 例外はエリアごとに `clear-areas.yml` に保存され、次回以降の消去でも自動的に残ります
   - もう一度 `/kessen clear exception` を実行するかログアウトするとモード終了
5. `/kessen clear list` で登録エリア一覧、`/kessen clear delete <エリア名>` で削除

## コマンド一覧

エイリアス: `/duel` (`/kessen` と同じ)

| コマンド | 説明 | 権限 (既定) |
| --- | --- | --- |
| `/kessen` または `/kessen menu` | 決闘メニューを開く | `kessen.duel` (全員) |
| `/kessen item` | 「決闘の書」を受け取る | `kessen.duel` (全員) |
| `/kessen item <プレイヤー\|セレクタ>` | 「決闘の書」を指定したプレイヤーに付与 (`@p` / `@a` / `@r` / `@s` やプレイヤー名。コマンドブロック・コンソールからも可) | `kessen.item` (OP) |
| `/kessen start <players...> [-fixed]` | バトルロイヤルを開始 (`-fixed` で装備固定) | `kessen.start` (OP) |
| `/kessen team <players...> vs <players...> [vs ...] [-fixed]` | チーム戦を開始 (`-fixed` で装備固定) | `kessen.start` (OP) |
| `/kessen loadout` / `/kessen loadout reset` | 固定装備セットを編集 / デフォルトに戻す | `kessen.loadout` (OP) |
| `/kessen stop` | 進行中の決闘を中止 | `kessen.stop` (OP) |
| `/kessen win <player>` | 指定プレイヤーの勝利として終了 | `kessen.stop` (OP) |
| `/kessen accept <ID>` | 申請を承認 | `kessen.duel` (全員) |
| `/kessen deny <ID>` (`decline` / `reject` も可) | 申請を拒否 (承認済みなら辞退、申請者なら取り下げ) | `kessen.duel` (全員) |
| `/kessen withdraw <ID>` | 自分が申請者なら取り下げ | `kessen.duel` (全員) |
| `/kessen status` | 現在の決闘状況と承認待ち申請を表示 | `kessen.duel` (全員) |
| `/kessen arena <add\|clear\|enable\|disable\|list>` | アリーナ設定 | `kessen.arena` (OP) |
| `/kessen clear register <エリア名>` | 視線先のマーカーと繋がるマーカー群をエリアとして登録 | `kessen.clear` (OP) |
| `/kessen clear <エリア名>` | 登録済みエリアを例外以外空気に消去 | `kessen.clear` (OP) |
| `/kessen clear exception` | 例外指定モードの開始/終了 (右クリック追加・左クリック解除) | `kessen.clear` (OP) |
| `/kessen clear list` / `/kessen clear delete <エリア名>` | 登録エリア一覧 / 削除 | `kessen.clear` (OP) |
| `/kessen reload` | `config.yml` を再読み込み | `kessen.admin` (OP) |

## 設定 (`plugins/KessenManage/config.yml`)

- `countdown-seconds`: 開始前のカウントダウン秒数 (0〜60、既定 3)
- `keep-inventory-on-death`: 決闘中の死亡時にアイテムと経験値を保持するか (既定 `true`)
- `victory.radius`: タイトルと効果音を届ける半径 (既定 200)
- `victory.title-format` / `subtitle-format`: 画面中央のタイトルとサブタイトル (`%winner%` が使えます)
- `victory.broadcast-format` / `draw-format`: チャット全体への勝利メッセージ / 引き分けメッセージ (`%winner%` / `%loser%`)
- `victory.sound.*`: 効果音のキー・音量・ピッチ
- `victory.fade-in-ticks` / `stay-ticks` / `fade-out-ticks`: タイトルの表示時間 (20 ticks = 1 秒)
- `reward.*`: 報酬の有効/無効、付与対象、アイテム
- `request.timeout-seconds`: 申請の期限 (5〜3600 秒、既定 60)
- `teams.names`: チーム名 (最大 4 件)
- `menu-item.*`: 「決闘の書」の有効/無効、参加時配布、ドロップ禁止、素材、名前、説明文
- `arena.*`: アリーナの有効/無効とスポーン地点
- `clear.marker-material`: エリアの柱として使うマーカーブロック (既定 `GOLD_BLOCK`)
- `clear.blocks-per-tick`: 1ティックあたりに空気へ置き換える最大ブロック数 (既定 2000)

マーカーエリアと例外のデータは `plugins/KessenManage/clear-areas.yml` に保存されます。
固定装備セットは `plugins/KessenManage/loadout.yml`、決闘中に退避したプレイヤーの所持品は `plugins/KessenManage/saved-inventories.yml` に保存されます。

書式には MiniMessage 記法 (`<gold>`, `<bold>` など) が使えます。`%winner%` / `%loser%` に置き換わる値はタグとして解釈されません。設定値が欠けている・不正な場合は警告ログを出し、安全な既定値で動作します。

## ビルド・起動

- 必要環境: Java 25 (JDK 25) / Gradle 9.9.0 (同梱の Gradle Wrapper を利用できます)
- ビルド: `.\gradlew.bat build` → `build/libs/KessenManage-1.1.0.jar` が生成されます
- テスト: `.\gradlew.bat test` (ユニットテスト 61 件)
- 開発用サーバー: `.\gradlew.bat runServer` (Paper 26.3 を起動。初回は `run/eula.txt` に `eula=true` の記入が必要です)
- 本番サーバーへの導入: `KessenManage-1.1.0.jar` を `plugins/` に配置します


## 補足

- `/kessen arena` で設定を保存すると、Bukkit の仕様により `config.yml` のコメントが失われます (設定値は保持されます)。マーカーエリア機能は別ファイル `clear-areas.yml` に保存するため、`config.yml` のコメントは失われません。
- ユニットテストは `KessenSettings` / `TeamParser` / `DuelSession` / `DuelProposal` / `VictoryTitleFitter` / `ClearArea` / `LoadoutLayout` を対象に 61 件用意しています。