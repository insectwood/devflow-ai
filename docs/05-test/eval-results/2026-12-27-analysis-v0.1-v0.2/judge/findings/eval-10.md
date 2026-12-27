# eval-10 — findings

## Finding 1

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-003, REQ-004

REQ-003は与信限度額を超える受注を登録できないとする一方、REQ-004は営業課長の承認があれば登録できるとしている。REQ-003に承認時の例外を明記するか、超過受注は承認待ちとして保存するのかを決める必要がある。

## Finding 2

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-009, REQ-024

出荷指示の締め時刻が、REQ-009では17時まで当日出荷指示、REQ-024では15時締め・以降は翌営業日となっており矛盾する。締め時刻を一本化し、締め時刻ちょうどの受注の扱いも定める必要がある。

## Finding 3

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-026, REQ-027

REQ-026は24時間365日の無停止利用を求めるが、REQ-027は毎日午前2時から4時の停止を定めている。計画停止を稼働時間の対象外とするか、無停止でバックアップする方式にするかを決める必要がある。

## Finding 4

- kind: MISSING
- severity: ERROR
- requirements: REQ-009, REQ-019, REQ-024

請求書は出荷した受注をまとめるが、出荷実績を登録する機能がない。誰がどの操作で出荷を確定するか、分割出荷や欠品時の扱い、出荷指示の出力先を定める必要がある。

## Finding 5

- kind: MISSING
- severity: ERROR
- requirements: REQ-005, REQ-013, REQ-017, REQ-018

在庫照会や発注案作成は在庫数を前提とするが、在庫を増減させる要件がない。入荷・出荷・取消での更新時点、引当の有無、棚卸などの在庫調整、表示する在庫数の定義（実在庫か引当可能数か）を決める必要がある。

## Finding 6

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-001, REQ-004, REQ-006, REQ-007, REQ-009, REQ-010, REQ-011, REQ-023

受注の状態の種類と遷移が定義されていない。「登録」と「確定」の違い、承認待ち、出荷指示済、出荷済、取消などの状態と、各状態で可能な操作（変更・取消・出荷指示・請書発行）を決める必要がある。

## Finding 7

- kind: MISSING
- severity: ERROR
- requirements: REQ-004, REQ-023, REQ-024

与信超過と値引きの承認を行う機能が具体化されていない。申請、承認、却下・差し戻し、通知、承認者不在時の代行、両方に該当する場合の扱い、承認が締め時刻を過ぎた場合の出荷指示日を定める必要がある。

## Finding 8

- kind: MISSING
- severity: ERROR
- requirements: REQ-009, REQ-010, REQ-011, REQ-013, REQ-016, REQ-019, REQ-028

役割の一覧と役割ごとに許可する操作が定義されていない。商品管理、受注検索、請書発行、請求書作成、発注案の確認、出荷指示の担当者も不明である。役割と操作の権限表、他の担当者の受注を操作できるかを決める必要がある。

## Finding 9

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-003, REQ-004, REQ-015

与信限度額を営業担当者自身が登録・変更できるため、与信確認や超過承認を回避できる。限度額の変更に承認や別の権限を必要とするかを確認し、決める必要がある。

## Finding 10

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-003, REQ-015, REQ-020

与信判定の「未回収額」と「受注金額」の定義がない。未出荷・未請求の受注を含むか、消費税や値引きの扱い、限度額未設定の取引先の扱いを決める必要がある。

## Finding 11

- kind: MISSING
- severity: WARN
- requirements: REQ-003, REQ-006, REQ-023

受注変更時に与信確認と値引き承認を再実施するかが定められていない。数量増で限度額を超える場合の扱い、承認済み受注の変更時の再承認、値引率も変更できるのかを決める必要がある。

## Finding 12

- kind: MISSING
- severity: WARN
- requirements: REQ-001, REQ-005, REQ-009, REQ-024

受注数量が在庫数を超える場合や希望納期に間に合わない場合の扱いがない。登録を許可するか、警告するか、受注残として出荷指示を保留するか、発注につなげるかを決める必要がある。

## Finding 13

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-001, REQ-006, REQ-022

受注の入力条件が不足している。1受注に複数明細を持てるか、必須項目、数量の範囲と小数の可否、希望納期の指定可能な範囲、入力エラー時の扱いを決める必要がある。

## Finding 14

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-014, REQ-015, REQ-016

マスタの必須項目、形式、一意性（取引先・仕入先の識別コード、商品コード）、締め日の指定方法、削除や利用停止の扱いが定義されていない。取引のあるデータの変更が過去の伝票に影響するかも決める必要がある。

## Finding 15

- kind: AMBIGUOUS
- severity: INFO
- requirements: REQ-002, REQ-030

受注番号の体系（桁数、年度などの区分）、欠番の許容、取消番号の再利用の可否、移行する受注の番号との重複回避方法を確認する必要がある。

## Finding 16

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-016, REQ-021, REQ-023

単価の決定ルールが不足している。取引先別単価がない場合に標準単価を使うか、初期表示の単価を手修正できるか、手修正を値引き承認の対象とするか、単価の設定担当者と適用期間を決める必要がある。

## Finding 17

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-022, REQ-023

値引率は「自由に設定」とあるが、入力可能な範囲（負の値、100%など）、小数桁、値引後金額の端数処理が未定である。これらを定める必要がある。

## Finding 18

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-008

「できるだけ早く」納期を回答するという記述では、システムに必要な機能も合否も判断できない。回答期限、納期の算出根拠（在庫・入荷予定）、回答の記録や通知方法を決める必要がある。

## Finding 19

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-009, REQ-024

出荷指示を自動で作成するか担当者が操作するかが不明である。営業日カレンダー、休業日の受注の扱い、希望納期が先の受注も登録当日や翌営業日に指示するのかを決める必要がある。

## Finding 20

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-012, REQ-013, REQ-016

発注案の作成条件が不明である。「在庫が少なく」の基準、発注数量の算出方法、商品と仕入先の対応、発注残の考慮、作成の時期、発注案を確認して発注にする手順を決める必要がある。

## Finding 21

- kind: MISSING
- severity: WARN
- requirements: REQ-012, REQ-029

操作履歴の対象に発注の変更・取消が含まれるが、発注を変更・取消する機能がない。可能な担当者と条件（入荷前のみ等）を定める必要がある。

## Finding 22

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-017, REQ-018

入荷と検品の例外処理が不足している。分割入荷、過剰入荷、不良品の扱い、差異として記録する項目、発注の完了条件、在庫に反映する数量、入荷登録の訂正方法を決める必要がある。

## Finding 23

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-019

請求書の作成条件が不足している。自動か手動か、対象期間の基準日、消費税と端数処理、前回繰越の有無、締め日が休日の場合、再発行や訂正の方法を決める必要がある。

## Finding 24

- kind: MISSING
- severity: WARN
- requirements: REQ-020

入金の登録方法と消込の例外が定められていない。手入力か取込か、一部入金、過入金、複数請求書への一括入金、振込手数料の差額、消込の取消の扱いを決める必要がある。

## Finding 25

- kind: MISSING
- severity: WARN
- requirements: REQ-006, REQ-007, REQ-011, REQ-023

受注の変更・取消後の注文請書の再発行や、承認待ちの受注で請書を出力できるかが定められていない。出力できる状態、記載項目、再発行の扱いを決める必要がある。

## Finding 26

- kind: MISSING
- severity: WARN
- requirements: REQ-003, REQ-006, REQ-007, REQ-009

同じデータの同時更新や、同時登録による与信限度額のすり抜け、変更と出荷指示作成の競合への対処がない。排他の方法と利用者への通知を定める必要がある。

## Finding 27

- kind: MISSING
- severity: WARN
- requirements: REQ-028

利用者の認証とセキュリティの要件がない。ログイン方法、アカウントの登録・停止、パスワード方針、通信の暗号化、利用場所（社内外）の制限を定める必要がある。

## Finding 28

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-025

「快適な速度」では合否を判断できない。対象画面や処理ごとの応答時間の目標と、前提となる同時利用者数・データ件数を決める必要がある。

## Finding 29

- kind: MISSING
- severity: WARN
- requirements: REQ-026, REQ-027

バックアップの保管世代・期間・場所、復旧手順、障害時の復旧目標時間と失ってよいデータの範囲、監視の要件がない。これらを定める必要がある。

## Finding 30

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-029

操作履歴の「一定期間」が未定である。保存期間、記録項目、閲覧できる人を決める必要がある。与信限度額・単価の変更や承認も記録対象にするかを確認すること。

## Finding 31

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-003, REQ-030

移行対象が受注と取引先のみで、商品、仕入先、在庫、発注残、請求・未回収額の扱いがない。未回収額がないと与信確認ができないため、対象範囲、期間、データの変換と照合方法、移行時期を決める必要がある。
