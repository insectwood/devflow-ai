# eval-09 — findings

## Finding 1

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-003, REQ-004

REQ-003は与信限度額を超える受注を登録できないとし、REQ-004は営業課長の承認があれば登録できるとしている。REQ-003に承認時の例外を明記するか決める必要がある。あわせて、承認を申請する時点で受注を仮登録するのか、承認待ちの状態を持つのかを決めること。

## Finding 2

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-009, REQ-024

出荷指示の締め時刻が、REQ-009では17時まで当日中、REQ-024では15時で以降は翌営業日となっており矛盾する。どちらが正しいか、取引先や商品などで締め時刻が分かれるのかを決める必要がある。

## Finding 3

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-026, REQ-027

REQ-026は24時間365日の無停止稼働を求めるが、REQ-027は毎日2時から4時に停止してバックアップするとしている。停止時間を稼働要件の例外とするか、無停止でバックアップする方式にするかを決める必要がある。

## Finding 4

- kind: MISSING
- severity: ERROR
- requirements: REQ-009, REQ-019

請求書は出荷した受注をまとめるが、出荷実績を登録または取り込む機能がない。誰がどう出荷を登録するか、分割出荷や欠品時の残数の扱いを定める必要がある。

## Finding 5

- kind: MISSING
- severity: ERROR
- requirements: REQ-005, REQ-013, REQ-017

在庫数の照会と発注案の作成は在庫管理を前提とするが、在庫を増減させる処理が定義されていない。入荷・出荷・受注引当・返品・棚卸調整のどれで在庫を更新するか、「現在の在庫数」が引当済み分を含むかを決める必要がある。

## Finding 6

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-003, REQ-020

与信判定の「未回収額」と「受注金額」の定義がない。未回収額に未請求の出荷分や未出荷の受注を含むか、金額は値引後か、税込か、同じ取引先への同時登録をどう扱うかを決める必要がある。

## Finding 7

- kind: MISSING
- severity: ERROR
- requirements: REQ-004, REQ-023

営業課長の承認を行う機能の定義がない。申請、承認、差戻し・却下、通知、代理承認、承認後に内容を変更した場合の再承認を定める必要がある。与信超過と値引超過が同時に起きた場合の承認の扱いも決めること。

## Finding 8

- kind: MISSING
- severity: ERROR
- requirements: REQ-003, REQ-006, REQ-023

受注変更時に与信限度額と値引承認を再確認するかが定められていない。このままでは変更で数量を増やすと限度額や承認を回避できる。再確認の条件と、超過時の扱いを決める必要がある。

## Finding 9

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-006, REQ-007, REQ-009, REQ-010, REQ-011, REQ-023

受注の状態の種類と遷移が定義されていない。REQ-023の「確定」と「登録」の違い、承認待ち・出荷指示済・出荷済・請求済・取消などの状態を定義し、承認前の受注が出荷指示や注文請書の対象になるかを決める必要がある。

## Finding 10

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-009, REQ-024

出荷指示を自動で作成するのか担当者が作成するのか、対象と担当が不明である。希望納期が先の受注、承認待ち、在庫不足の受注の扱いと、営業日の定義、締め時刻後や休日の登録の扱いを決める必要がある。

## Finding 11

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-001, REQ-022, REQ-023

受注が1件で複数の明細（商品）を持てるかが不明である。REQ-001には明細の記述がないが、REQ-022と023は明細を前提にしている。明細構成と、希望納期を受注単位と明細単位のどちらで持つかを決める必要がある。

## Finding 12

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-001, REQ-012, REQ-017

受注・発注の入力条件が未定である。必須項目、数量の範囲と小数の可否、納期や入荷予定日に過去日を許すか、存在しない取引先・商品の扱い、エラー時の表示を定める必要がある。

## Finding 13

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-014, REQ-015, REQ-016

マスタの入力条件が未定である。必須項目、商品コードや取引先・仕入先の一意性と重複チェック、締め日の指定方法（月末など）、与信限度額や標準単価の範囲を定める必要がある。

## Finding 14

- kind: MISSING
- severity: WARN
- requirements: REQ-014, REQ-015, REQ-016

取引先・仕入先・商品の削除や利用停止の機能がない。取引のあるデータを削除できるか、利用停止後の受注・発注や過去伝票の表示をどう扱うかを定める必要がある。

## Finding 15

- kind: AMBIGUOUS
- severity: INFO
- requirements: REQ-002

受注番号の体系（桁数、形式、年度ごとの採番有無）と、取消した受注の番号を欠番にするかを確認する必要がある。

## Finding 16

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-016, REQ-021

初期表示する単価の扱いが不明である。取引先別単価がない場合に標準単価を使うか、単価を手入力で変更できるか、適用期間を持つか、誰が取引先別単価を設定するかを決める必要がある。

## Finding 17

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-021, REQ-022, REQ-023

値引率は「自由に設定」とあるが、上限・下限と小数桁がない。10%超は承認が必要という条件との関係を含め、入力できる範囲を定める必要がある。取引先別単価や単価の手修正による実質値引が承認対象かも決めること。

## Finding 18

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-008

「できるだけ早く」は判定できず、システムに求める機能も不明である。納期の算出根拠（在庫、入荷予定など）、回答期限、回答の手段、回答納期の記録要否を決める必要がある。

## Finding 19

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-013

発注案の作成条件がない。「在庫が少なく」の基準（発注点など）、発注数量と仕入先の決め方、実行の時期、発注残がある場合の扱い、発注案を確認して発注にする手順を定める必要がある。

## Finding 20

- kind: MISSING
- severity: WARN
- requirements: REQ-012, REQ-029

REQ-029は発注の変更・取消の履歴保存を前提とするが、発注を変更・取消する機能がない。可能な条件（入荷前など）と担当者を定める必要がある。

## Finding 21

- kind: MISSING
- severity: WARN
- requirements: REQ-017, REQ-018

入荷数量の差異を記録した後の処理がない。不足分を発注残として分納を待つか打ち切るか、超過分を受け入れるか返品するか、不良品の扱いと購買担当者への連絡を定める必要がある。

## Finding 22

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-019

請求書の作成条件が不足している。消費税と端数処理、対象期間の基準日、締め日が休日の場合、二重請求の防止、訂正・再発行、返品の反映、自動作成か手動かと担当者を決める必要がある。

## Finding 23

- kind: MISSING
- severity: WARN
- requirements: REQ-020

入金消込の例外が定められていない。一部入金、過入金、複数請求書の一括入金、手数料差引、消込の取消をどう扱うか、入金データを手入力するか取り込むかを決める必要がある。

## Finding 24

- kind: MISSING
- severity: WARN
- requirements: REQ-028

利用者の認証（ログイン）と、利用者・役割を登録、変更、停止する機能がない。認証方式、パスワード等の条件、アカウント管理の担当者を定める必要がある。

## Finding 25

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-010, REQ-011, REQ-013, REQ-016, REQ-019, REQ-021, REQ-028

役割ごとの権限が定義されていない。商品管理、取引先別単価、一覧検索、注文請書、発注案、請求書作成は担当が不明である。他の担当者の受注を閲覧・変更できるかも含め、役割と操作の対応表を定める必要がある。

## Finding 26

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-003, REQ-004, REQ-015

営業担当者が与信限度額を自分で変更できるため、与信確認や課長承認を回避できる。限度額の変更に承認を必要とするか、別の役割に限るか、変更履歴を残すかを決める必要がある。

## Finding 27

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-029

操作履歴の「一定期間」が未定である。保存期間、記録項目（操作者、日時、変更前後の値）、閲覧できる人を決めること。承認、入金消込、マスタ変更も対象にするかを確認する必要がある。

## Finding 28

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-025

「快適な速度」は判定できない。対象画面・操作ごとの目標応答時間と、前提となる同時利用者数、データ件数を定める必要がある。

## Finding 29

- kind: MISSING
- severity: WARN
- requirements: REQ-026, REQ-027

障害時の復旧目標（どの時点まで戻すか、復旧までの時間）、バックアップの保管世代・保管場所、復元手順、監視と障害通知の要件がない。停止できる時間の考え方と合わせて定める必要がある。

## Finding 30

- kind: MISSING
- severity: WARN
- requirements: the whole project

権限以外のセキュリティ要件がない。通信とデータの暗号化、社外からの利用可否、ログインの記録、不正アクセス対策などの要否を定める必要がある。

## Finding 31

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-003, REQ-005, REQ-030

移行対象が受注と取引先だけで、商品、仕入先、取引先別単価、在庫、発注残、請求・未回収残高がない。これらがないと与信確認や在庫照会ができない。対象、期間、データの整え方、移行時期と確認方法を決める必要がある。

## Finding 32

- kind: MISSING
- severity: INFO
- requirements: REQ-007, REQ-019

出荷後の返品、交換、受注訂正の扱いがない。対象外とするか、在庫と請求に反映する機能を設けるかを確認する必要がある。

## Finding 33

- kind: MISSING
- severity: INFO
- requirements: the whole project

会計システムや倉庫システムなど外部システムとの連携の記述がない。連携の有無と、仕入先への支払管理や発注書の出力が対象範囲かを確認する必要がある。
