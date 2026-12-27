# eval-07 — findings

## Finding 1

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-003, REQ-004

REQ-003は与信限度額を超える受注を登録できないとし、REQ-004は営業課長の承認があれば登録できるとしている。REQ-003に承認時の例外を明記するかを決める必要がある。あわせて、承認を得るまで受注をどの状態で保持するか（承認待ちで保存するのか、承認後に登録するのか）も決める必要がある。

## Finding 2

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-009, REQ-024

出荷指示の締め時刻が、REQ-009では17時（当日中に作成）、REQ-024では15時（15時より後は翌営業日）で矛盾している。15時から17時に登録された受注の扱いが決まらないため、締め時刻を一つに統一する必要がある。あわせて、締め時刻ちょうどの扱いと、非営業日に登録された受注の扱いも確認すること。

## Finding 3

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-026, REQ-027

REQ-026は24時間365日の無停止稼働を求めているが、REQ-027は毎日午前2時から4時にシステムを停止してバックアップするとしている。計画停止を稼働時間の対象外とするか、無停止でバックアップする方式にするかを決める必要がある。

## Finding 4

- kind: MISSING
- severity: ERROR
- requirements: REQ-009, REQ-019

請求書は出荷した受注をまとめて作成するが、出荷実績を登録する機能がない。出荷指示の出力先と内容、出荷の登録者、分割出荷や欠品の扱い、請求対象となる出荷の判定基準を要件に追加する必要がある。

## Finding 5

- kind: MISSING
- severity: ERROR
- requirements: REQ-005, REQ-013, REQ-017

在庫数の照会や発注案の作成は在庫管理を前提としているが、在庫を増減・管理する機能がない。入荷・出荷・取消での在庫更新の時点、受注時の引当の有無、棚卸と在庫調整、倉庫が複数あるかを決める必要がある。「現在の在庫数」が実在庫か引当可能数かも定義すること。

## Finding 6

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-006, REQ-007, REQ-009, REQ-010, REQ-023

受注の状態が定義されていない。「登録」「確定」「承認待ち」「出荷指示済」「出荷済」「請求済」「取消」などの状態と遷移、各状態で可能な操作を決める必要がある。特にREQ-023の「確定」と他要件の「登録」の関係、承認前の受注を出荷指示の対象にするかを明確にすること。

## Finding 7

- kind: MISSING
- severity: WARN
- requirements: REQ-004, REQ-023

限度額超過と値引きの承認が必要だが、承認の申請、承認、差戻し・却下、通知、承認待ち一覧の機能がない。これらの操作に加え、営業課長が不在の場合の代理承認、両方の条件に該当する受注の承認方法を決める必要がある。

## Finding 8

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-003

与信確認の「未回収額」と「受注金額」の定義がない。未回収額に未請求の出荷分や未出荷の受注残を含めるか、金額が税込か税抜か、値引後の金額かを決める必要がある。受注残を含めない場合、複数の受注で限度額を超えるおそれがある。

## Finding 9

- kind: MISSING
- severity: WARN
- requirements: REQ-003, REQ-004, REQ-006, REQ-023

受注変更で数量が増えた場合の与信限度額の再確認と、値引率や金額が変わった場合や承認済の受注を変更した場合の再承認が定められていない。変更時に適用する確認と承認のルールを決める必要がある。

## Finding 10

- kind: MISSING
- severity: WARN
- requirements: REQ-001, REQ-005, REQ-009

受注時や出荷指示時に在庫が不足する場合の扱いがない。受注を許可するか、警告のみとするか、入荷待ちや分割出荷とするか、出荷指示をどうするかを決める必要がある。

## Finding 11

- kind: MISSING
- severity: WARN
- requirements: REQ-006, REQ-007, REQ-019

出荷指示後や出荷後の変更・取消、返品、請求後の訂正（赤伝や請求書の再発行）の扱いがない。対応するかどうか、対応する場合の操作者と在庫・請求への反映方法を決める必要がある。

## Finding 12

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-009, REQ-024

出荷指示を自動で作成するのか、担当者が操作するのかが不明である。作成の契機と担当者、作成に失敗した場合や作成漏れの検知方法、営業日の定義（休日カレンダーの管理）を決める必要がある。

## Finding 13

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-001, REQ-006

受注の入力条件が決まっていない。必須項目、1受注に複数の商品明細を持てるか、数量の範囲と小数の可否、希望納期に指定できる日付、入力誤り時の扱いを定める必要がある。

## Finding 14

- kind: AMBIGUOUS
- severity: INFO
- requirements: REQ-002

受注番号の形式、桁数、年度などでの採番リセットの有無、取消した受注の番号を欠番とするかを確認すること。

## Finding 15

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-021, REQ-022, REQ-023

値引率を「自由に」設定できるとあるが、下限・上限（100%や負の値の可否）、小数の桁数、値引後金額の端数処理が決まっていない。10%超の判定基準となる単価が標準単価か取引先別単価かも決める必要がある。単価を直接変更して承認を回避できないかも確認すること。

## Finding 16

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-016, REQ-021

取引先別単価が未設定の場合に標準単価を使うか、初期表示された単価を手で変更できるか、適用期間や改定履歴を持つかが不明である。単価の決定ルールと、登録済の受注に単価改定を反映しないことの要否を決める必要がある。

## Finding 17

- kind: MISSING
- severity: ERROR
- requirements: REQ-011, REQ-019

消費税の計算と端数処理の要件がない。税率（複数税率を含む）、税の計算単位（明細か請求書か）、適格請求書の記載事項への対応、注文請書や請求書の金額表示を決める必要がある。

## Finding 18

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-015, REQ-019

請求書作成の条件が不足している。締め日の指定方法（月末など）、作成の担当者と契機、出力形式と記載項目、支払期日、締め日後に判明した出荷の扱い、二重請求の防止方法を決める必要がある。

## Finding 19

- kind: MISSING
- severity: WARN
- requirements: REQ-020

入金消込の前提となる入金データの登録・取込の方法がない。一部入金、過入金、複数の請求書への一括入金、振込手数料などの差額、消込の取消の扱いも決める必要がある。

## Finding 20

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-012, REQ-013

「在庫が少なくなった」の判定基準がない。商品ごとの発注点の有無、発注残の考慮、発注数量と仕入先の決め方、作成の時点を決める必要がある。発注案を確認して発注にする操作も定義すること。

## Finding 21

- kind: MISSING
- severity: WARN
- requirements: REQ-012, REQ-029

REQ-029は発注の変更・取消を前提としているが、その機能の要件がない。発注一覧・検索、発注書の出力の要否も含め、変更・取消が可能な条件を定義する必要がある。

## Finding 22

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-017, REQ-018

分割入荷や過剰入荷を認めるか、差異を記録した後の処理（発注残の継続・打切り、返品、在庫への反映）が不明である。発注にない入荷や不良品の扱いと、検品の担当者も決める必要がある。

## Finding 23

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-008

「できるだけ早く」は判定できず、納期回答の機能も不明である。回答する納期の算出根拠（在庫、入荷予定、出荷リードタイム）、回答の記録と通知方法、回答期限の目標を決める必要がある。

## Finding 24

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-009, REQ-011, REQ-016, REQ-019, REQ-028

役割ごとの権限が定義されていない。商品管理の担当者、出荷指示・請求書作成・注文請書発行の実行者、参照範囲（自分の受注のみか全件か）を含む権限表を作成する必要がある。

## Finding 25

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-003, REQ-004, REQ-015

営業担当者が与信限度額を自ら変更できるため、REQ-003の与信確認やREQ-004の承認を回避できる。与信限度額の変更に承認や別の権限を必要とするかを決める必要がある。

## Finding 26

- kind: MISSING
- severity: WARN
- requirements: REQ-028

利用者の認証と利用者・役割の管理の要件がない。ログイン方式、パスワード規則、アカウントの登録・停止、通信の暗号化などのセキュリティ要件を定める必要がある。

## Finding 27

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-014, REQ-015, REQ-016

取引先・仕入先・商品の各マスタで、必須項目、コードの一意性、形式、削除や利用停止の扱いが定められていない。特に取引中のデータがあるマスタを削除・変更した場合の扱いを決める必要がある。

## Finding 28

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-025

「快適な速度」は判定できない。対象の画面や操作ごとの目標応答時間と、前提となる利用者数、同時接続数、データ件数を決める必要がある。

## Finding 29

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-029

操作履歴の保存期間が「一定期間」で未定である。期間、記録項目（操作者、日時、変更前後の値）、参照できる人を決める必要がある。承認、与信限度額や単価の変更、入金消込を記録対象にするかも確認すること。

## Finding 30

- kind: MISSING
- severity: WARN
- requirements: REQ-026, REQ-027

バックアップの保存期間・保管場所と、障害時の復旧手順、目標復旧時間、どの時点まで復旧するかの目標がない。障害の監視と通知を含めて、運用要件を定める必要がある。

## Finding 31

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-030, REQ-003, REQ-005, REQ-021

移行対象が受注と取引先のみで、商品、仕入先、取引先別単価、在庫、発注残、未回収額が含まれていない。対象データと期間、移行元の項目との対応、不整合データの扱い、移行結果の確認方法、切替時期を決める必要がある。

## Finding 32

- kind: MISSING
- severity: INFO
- requirements: REQ-003, REQ-006

複数の利用者が同じ受注を同時に更新した場合や、同じ取引先・商品の受注を同時に登録した場合の排他制御が定められていない。与信確認と在庫の整合性を保つ方法を確認すること。
